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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class OpenAiCompatibleChatProviderTest {

    private AiProperties.OpenAiCompat cfg() {
        AiProperties.OpenAiCompat c = new AiProperties.OpenAiCompat();
        c.setBaseUrl("https://api.openai.com/v1");
        c.setApiKey("sk-test");
        return c;
    }

    private ChatRequest req() {
        return ChatRequest.builder().model("gpt-4o-mini").userMessage("hi").build();
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> resp(int code, String body) {
        HttpResponse<String> r = mock(HttpResponse.class);
        org.mockito.Mockito.when(r.statusCode()).thenReturn(code);
        org.mockito.Mockito.when(r.body()).thenReturn(body);
        return r;
    }

    @Test
    void parsesSuccess() throws Exception {
        HttpClient http = mock(HttpClient.class);
        String json = "{\"id\":\"c1\",\"model\":\"gpt-4o-mini\",\"created\":123,"
                + "\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"hello\"},"
                + "\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":5,\"completion_tokens\":2,\"total_tokens\":7}}";
        doReturn(resp(200, json)).when(http).send(any(), any());

        OpenAiCompatibleChatProvider p =
                new OpenAiCompatibleChatProvider(cfg(), Duration.ofSeconds(5), 0, new ObjectMapper(), http);

        ChatResponse r = p.chat(req());
        assertEquals("hello", r.content());
        assertEquals("c1", r.id());
        assertEquals("gpt-4o-mini", r.model());
        assertEquals(7, r.usage().totalTokens());
        assertEquals("stop", r.choices().get(0).finishReason());
        assertEquals("assistant", r.choices().get(0).message().role().wireValue());
        verify(http, times(1)).send(any(), any());
    }

    @Test
    void nonRetriableBadRequestThrowsOnce() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(400, "{\"error\":\"bad\"}")).when(http).send(any(), any());
        OpenAiCompatibleChatProvider p =
                new OpenAiCompatibleChatProvider(cfg(), Duration.ofSeconds(5), 2, new ObjectMapper(), http);

        assertThrows(AiException.class, () -> p.chat(req()));
        verify(http, times(1)).send(any(), any());
    }

    @Test
    void retriableServerErrorRetriesThenThrows() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(500, "{}")).when(http).send(any(), any());
        OpenAiCompatibleChatProvider p =
                new OpenAiCompatibleChatProvider(cfg(), Duration.ofSeconds(5), 1, new ObjectMapper(), http);

        assertThrows(AiException.class, () -> p.chat(req()));
        verify(http, times(2)).send(any(), any());
    }

    @Test
    void networkErrorRetriesThenThrows() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doThrow(new IOException("boom")).when(http).send(any(), any());
        OpenAiCompatibleChatProvider p =
                new OpenAiCompatibleChatProvider(cfg(), Duration.ofSeconds(5), 1, new ObjectMapper(), http);

        assertThrows(AiException.class, () -> p.chat(req()));
        verify(http, times(2)).send(any(), any());
    }

    @Test
    void missingModelThrows() {
        OpenAiCompatibleChatProvider p =
                new OpenAiCompatibleChatProvider(cfg(), Duration.ofSeconds(5), 0, new ObjectMapper(), mock(HttpClient.class));
        assertThrows(AiException.class, () -> p.chat(ChatRequest.builder().userMessage("x").build()));
    }
}
