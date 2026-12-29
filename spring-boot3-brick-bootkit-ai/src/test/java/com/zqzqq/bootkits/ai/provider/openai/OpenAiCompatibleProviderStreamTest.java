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

import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.ToolCall;
import com.zqzqq.bootkits.ai.model.ToolSpec;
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

class OpenAiCompatibleProviderStreamTest {

    private AiProperties.OpenAiCompat cfg() {
        AiProperties.OpenAiCompat c = new AiProperties.OpenAiCompat();
        c.setBaseUrl("https://api.openai.com/v1");
        c.setApiKey("sk");
        c.setModel("gpt-4o-mini");
        return c;
    }

    @Test
    void streamAssemblesChunks() throws Exception {
        HttpClient http = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<Stream<String>> sse = mock(HttpResponse.class);
        when(sse.statusCode()).thenReturn(200);
        when(sse.body()).thenReturn(Stream.of(
                "data: {\"choices\":[{\"delta\":{\"content\":\"He\"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"llo\"}}]}",
                "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}",
                "data: [DONE]"));
        doReturn(sse).when(http).send(any(), any());

        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), new HttpJsonClient(http, Duration.ofSeconds(5), 0));

        List<ChatChunk> chunks = new ArrayList<>();
        AtomicBoolean done = new AtomicBoolean(false);
        p.stream(ChatRequest.builder().userMessage("hi").build(), new ChatStreamHandler() {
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
        assertTrue(chunks.get(chunks.size() - 1).done());
    }

    @Test
    void parsesToolCalls() throws Exception {
        HttpClient http = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<String> resp = mock(HttpResponse.class);
        when(resp.statusCode()).thenReturn(200);
        when(resp.body()).thenReturn("{\"id\":\"1\",\"model\":\"gpt-4o-mini\",\"choices\":[{\"index\":0,"
                + "\"message\":{\"role\":\"assistant\",\"content\":null,\"tool_calls\":[{\"id\":\"call_1\","
                + "\"type\":\"function\",\"function\":{\"name\":\"get_weather\",\"arguments\":\"{\\\"city\\\":\\\"NY\\\"}\"}}]},"
                + "\"finish_reason\":\"tool_calls\"}]}");
        doReturn(resp).when(http).send(any(), any());

        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), new HttpJsonClient(http, Duration.ofSeconds(5), 0));
        ChatResponse r = p.chat(ChatRequest.builder()
                .tools(List.of(new ToolSpec("get_weather", "天气", null)))
                .userMessage("天气如何").build());

        List<ToolCall> calls = r.choices().get(0).message().toolCalls();
        assertEquals(1, calls.size());
        assertEquals("get_weather", calls.get(0).name());
        assertEquals("tool_calls", r.choices().get(0).finishReason());
    }
}
