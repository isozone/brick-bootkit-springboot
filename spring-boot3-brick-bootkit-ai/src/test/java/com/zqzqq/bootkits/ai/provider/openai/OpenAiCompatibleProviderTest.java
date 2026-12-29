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
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.Capability;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpenAiCompatibleProviderTest {

    private AiProperties.OpenAiCompat cfg() {
        AiProperties.OpenAiCompat c = new AiProperties.OpenAiCompat();
        c.setBaseUrl("https://api.openai.com/v1");
        c.setApiKey("sk-test");
        c.setModel("gpt-4o-mini");
        c.setEmbeddingModel("text-embedding-3-small");
        c.setEmbeddingDimension(3);
        return c;
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> resp(int code, String body) {
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(code);
        when(r.body()).thenReturn(body);
        return r;
    }

    private HttpJsonClient clientReturning(HttpClient http) {
        return new HttpJsonClient(http, Duration.ofSeconds(5), 0);
    }

    @Test
    void exposesBothCapabilities() {
        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), mock(HttpJsonClient.class));
        assertEquals("openai-compat", p.providerId());
        assertTrue(p.capabilities().contains(Capability.CHAT));
        assertTrue(p.capabilities().contains(Capability.EMBEDDING));
        assertEquals(3, p.dimension());
    }

    @Test
    void chatUsesDefaultModelWhenUnset() throws Exception {
        HttpClient http = mock(HttpClient.class);
        String chatJson = "{\"id\":\"c1\",\"model\":\"gpt-4o-mini\",\"created\":1,"
                + "\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"hi\"},\"finish_reason\":\"stop\"}],"
                + "\"usage\":{\"prompt_tokens\":3,\"completion_tokens\":1,\"total_tokens\":4}}";
        doReturn(resp(200, chatJson)).when(http).send(any(), any());
        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), clientReturning(http));

        ChatResponse r = p.chat(ChatRequest.builder().userMessage("hello").build());
        assertEquals("hi", r.content());
        assertEquals("gpt-4o-mini", r.model());
        assertEquals(4, r.usage().totalTokens());
    }

    @Test
    void chatPassesRequestTimeoutToTransport() {
        HttpJsonClient http = mock(HttpJsonClient.class);
        when(http.postJson(any(), any(), any(), any(), any())).thenReturn(
                "{\"id\":\"c1\",\"model\":\"gpt-4o-mini\",\"choices\":[{\"index\":0,"
                        + "\"message\":{\"role\":\"assistant\",\"content\":\"hi\"},\"finish_reason\":\"stop\"}]}");
        Duration timeout = Duration.ofSeconds(2);
        new OpenAiCompatibleProvider(cfg(), http).chat(
                ChatRequest.builder().userMessage("hello").timeout(timeout).build());
        org.mockito.Mockito.verify(http).postJson(any(), any(), any(),
                org.mockito.ArgumentMatchers.eq("openai-compat"), org.mockito.ArgumentMatchers.eq(timeout));
    }

    @Test
    void embedParsesVectors() throws Exception {
        HttpClient http = mock(HttpClient.class);
        String embJson = "{\"model\":\"text-embedding-3-small\","
                + "\"data\":[{\"index\":0,\"embedding\":[0.1,0.2,0.3]},{\"index\":1,\"embedding\":[0.4,0.5,0.6]}],"
                + "\"usage\":{\"prompt_tokens\":5,\"total_tokens\":5}}";
        doReturn(resp(200, embJson)).when(http).send(any(), any());
        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), clientReturning(http));

        EmbeddingResult er = p.embed(EmbeddingRequest.builder().input("a").input("b").build());
        assertEquals(2, er.embeddings().size());
        assertEquals(3, er.firstVector().length);
        assertEquals("text-embedding-3-small", er.model());
        assertEquals(5, er.usage().totalTokens());
    }

    @Test
    void embedRejectsEmptyInputs() {
        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), mock(HttpJsonClient.class));
        assertThrows(AiException.class, () -> p.embed(EmbeddingRequest.builder().build()));
    }

    @Test
    void authErrorPropagates() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(401, "denied")).when(http).send(any(), any());
        OpenAiCompatibleProvider p = new OpenAiCompatibleProvider(cfg(), clientReturning(http));
        AiException e = assertThrows(AiException.class,
                () -> p.chat(ChatRequest.builder().userMessage("x").build()));
        assertEquals(FailureKind.AUTH, e.getKind());
    }
}
