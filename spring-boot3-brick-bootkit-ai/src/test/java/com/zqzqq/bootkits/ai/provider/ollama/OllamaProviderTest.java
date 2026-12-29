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
import com.zqzqq.bootkits.ai.exception.AiException;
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

class OllamaProviderTest {

    private AiProperties.OllamaCompat cfg() {
        AiProperties.OllamaCompat c = new AiProperties.OllamaCompat();
        c.setBaseUrl("http://localhost:11434");
        c.setModel("qwen2.5");
        c.setEmbeddingModel("nomic-embed-text");
        return c;
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> resp(int code, String body) {
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(code);
        when(r.body()).thenReturn(body);
        return r;
    }

    @Test
    void exposesChatAndEmbedding() {
        OllamaProvider p = new OllamaProvider(cfg(), mock(HttpJsonClient.class));
        assertEquals("ollama", p.providerId());
        assertTrue(p.capabilities().contains(Capability.CHAT));
        assertTrue(p.capabilities().contains(Capability.EMBEDDING));
    }

    @Test
    void chatParses() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(200, "{\"model\":\"qwen2.5\",\"message\":{\"role\":\"assistant\",\"content\":\"yo\"},\"done\":true,\"prompt_eval_count\":5,\"eval_count\":2}"))
                .when(http).send(any(), any());
        OllamaProvider p = new OllamaProvider(cfg(), new HttpJsonClient(http, Duration.ofSeconds(5), 0));
        ChatResponse r = p.chat(ChatRequest.builder().userMessage("hi").build());
        assertEquals("yo", r.content());
        assertEquals(5, r.usage().promptTokens());
        assertEquals(2, r.usage().completionTokens());
    }

    @Test
    void embedParses() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(200, "{\"embeddings\":[[0.1,0.2],[0.3,0.4]]}")).when(http).send(any(), any());
        OllamaProvider p = new OllamaProvider(cfg(), new HttpJsonClient(http, Duration.ofSeconds(5), 0));
        EmbeddingResult er = p.embed(EmbeddingRequest.builder().input("a").input("b").build());
        assertEquals(2, er.embeddings().size());
        assertEquals(2, er.firstVector().length);
    }

    @Test
    void embedRejectsEmpty() {
        OllamaProvider p = new OllamaProvider(cfg(), mock(HttpJsonClient.class));
        assertThrows(AiException.class, () -> p.embed(EmbeddingRequest.builder().build()));
    }
}
