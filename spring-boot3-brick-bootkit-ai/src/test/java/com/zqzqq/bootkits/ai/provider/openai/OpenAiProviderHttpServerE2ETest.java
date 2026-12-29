/**
 * Copyright 2019-Present starBlues and the brick-bootkit contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.zqzqq.bootkits.ai.provider.openai;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端：真实 JDK HttpClient 经本地 HttpServer 走 OpenAI 兼容协议（含 SSE 流式与 embeddings），
 * 验证 provider + 传输层 + 解析整链路。仅回环地址，无外部网络。
 */
class OpenAiProviderHttpServerE2ETest {

    private static HttpServer server;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", OpenAiProviderHttpServerE2ETest::handleChat);
        server.createContext("/v1/embeddings", OpenAiProviderHttpServerE2ETest::handleEmbed);
        server.setExecutor(null);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            in.transferTo(bos);
            return bos.toString(StandardCharsets.UTF_8);
        }
    }

    private static void respond(HttpExchange ex, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void handleChat(HttpExchange ex) throws IOException {
        String req = readBody(ex);
        boolean stream = req.contains("\"stream\":true");
        if (stream) {
            String sse = "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"pi\"}}]}\n\n"
                    + "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"ng\"}}]}\n\n"
                    + "data: {\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n"
                    + "data: [DONE]\n\n";
            respond(ex, 200, "text/event-stream", sse);
        } else {
            respond(ex, 200, "application/json",
                    "{\"id\":\"1\",\"model\":\"gpt\",\"created\":1,\"choices\":[{\"index\":0,"
                            + "\"message\":{\"role\":\"assistant\",\"content\":\"pong\"},\"finish_reason\":\"stop\"}]}");
        }
    }

    private static void handleEmbed(HttpExchange ex) throws IOException {
        readBody(ex);
        respond(ex, 200, "application/json",
                "{\"model\":\"text-embedding-3-small\",\"data\":[{\"index\":0,\"embedding\":[0.1,0.2]}],"
                        + "\"usage\":{\"prompt_tokens\":1,\"total_tokens\":1}}");
    }

    private OpenAiCompatibleProvider provider() {
        AiProperties.OpenAiCompat cfg = new AiProperties.OpenAiCompat();
        cfg.setBaseUrl(baseUrl);
        cfg.setApiKey("sk-e2e");
        cfg.setModel("gpt");
        cfg.setEmbeddingModel("text-embedding-3-small");
        cfg.setEmbeddingDimension(2);
        return new OpenAiCompatibleProvider(cfg, new HttpJsonClient(Duration.ofSeconds(10), 0));
    }

    @Test
    void chatRoundTrip() {
        ChatResponse r = provider().chat(ChatRequest.builder().userMessage("ping").build());
        assertEquals("pong", r.content());
    }

    @Test
    void streamRoundTrip() {
        List<ChatChunk> chunks = new ArrayList<>();
        AtomicBoolean done = new AtomicBoolean(false);
        provider().stream(ChatRequest.builder().userMessage("ping").build(), new ChatStreamHandler() {
            @Override
            public void onChunk(ChatChunk c) {
                chunks.add(c);
            }

            @Override
            public void onComplete() {
                done.set(true);
            }
        });
        String assembled = chunks.stream().map(ChatChunk::content).filter(java.util.Objects::nonNull)
                .collect(Collectors.joining());
        assertEquals("ping", assembled);
        assertTrue(done.get());
    }

    @Test
    void embedRoundTrip() {
        EmbeddingResult er = provider().embed(EmbeddingRequest.builder().input("hello").build());
        assertEquals(1, er.embeddings().size());
        assertEquals(2, er.firstVector().length);
    }
}
