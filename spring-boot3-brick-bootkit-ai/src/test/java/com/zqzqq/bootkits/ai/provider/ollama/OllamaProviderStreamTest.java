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

package com.zqzqq.bootkits.ai.provider.ollama;

import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OllamaProviderStreamTest {

    @Test
    void ndjsonStreamAssemblesChunks() throws Exception {
        AiProperties.OllamaCompat cfg = new AiProperties.OllamaCompat();
        cfg.setBaseUrl("http://localhost:11434");
        cfg.setModel("qwen2.5");

        HttpClient http = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<Stream<String>> resp = mock(HttpResponse.class);
        when(resp.statusCode()).thenReturn(200);
        when(resp.body()).thenReturn(Stream.of(
                "{\"message\":{\"role\":\"assistant\",\"content\":\"He\"}}",
                "{\"message\":{\"role\":\"assistant\",\"content\":\"llo\"},\"done\":true}"));
        doReturn(resp).when(http).send(any(), any());

        OllamaProvider provider = new OllamaProvider(cfg, new HttpJsonClient(http, Duration.ofSeconds(5), 0));

        List<ChatChunk> chunks = new ArrayList<>();
        AtomicBoolean done = new AtomicBoolean(false);
        provider.stream(ChatRequest.builder().userMessage("hi").build(), new ChatStreamHandler() {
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
        assertEquals("Hello", assembled);
        assertTrue(done.get());
    }
}
