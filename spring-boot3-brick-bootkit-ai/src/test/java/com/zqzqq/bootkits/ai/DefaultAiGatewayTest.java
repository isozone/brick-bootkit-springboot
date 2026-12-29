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

package com.zqzqq.bootkits.ai;

import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefaultAiGatewayTest {

    static final class CountChat implements ChatModel {
        final String id;
        final FailureKind failKind;
        int calls;

        CountChat(String id, FailureKind failKind) {
            this.id = id;
            this.failKind = failKind;
        }

        @Override
        public String providerId() {
            return id;
        }

        @Override
        public String defaultModel() {
            return "mdef";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            calls++;
            if (failKind != null) {
                throw new AiException(id, failKind, "boom");
            }
            String model = request.model() != null ? request.model() : defaultModel();
            return new ChatResponse("i", model, 0, List.of(new ChatChoice(0, ChatMessage.assistant("R-" + id), "stop")), null);
        }
    }

    static final class CountEmbed implements EmbeddingModel {
        final String id;
        int calls;

        CountEmbed(String id) {
            this.id = id;
        }

        @Override
        public String providerId() {
            return id;
        }

        @Override
        public String defaultModel() {
            return "mdef";
        }

        @Override
        public String defaultEmbeddingModel() {
            return "embed-m";
        }

        @Override
        public EmbeddingResult embed(EmbeddingRequest request) {
            calls++;
            return new EmbeddingResult("embed-m", List.of(new Embedding(0, new float[]{0.1f, 0.2f})), null);
        }
    }

    private DefaultAiGateway gateway(AiProperties props, Object... providers) {
        List<com.zqzqq.bootkits.ai.spi.AiProvider> list = List.of(providers).stream()
                .map(p -> (com.zqzqq.bootkits.ai.spi.AiProvider) p).toList();
        ProviderRegistry registry = new ProviderRegistry(list);
        return new DefaultAiGateway(new ChainResolver(registry), registry, props);
    }

    @Test
    void routesByAutoDiscovery() {
        CountChat a = new CountChat("a", null);
        DefaultAiGateway g = gateway(new AiProperties(), a);
        ChatResponse r = g.chat(ChatRequest.builder().userMessage("hi").build());
        assertEquals("R-a", r.content());
        assertEquals("mdef", r.model());
        assertEquals("a", g.chatProvider().providerId());
    }

    @Test
    void failsOverOnRetryable() {
        CountChat a = new CountChat("a", FailureKind.RETRYABLE);
        CountChat b = new CountChat("b", null);
        DefaultAiGateway g = gateway(new AiProperties(), a, b);
        assertEquals("R-b", g.chat("hi").content());
        assertEquals(1, a.calls);
        assertEquals(1, b.calls);
    }

    @Test
    void authDoesNotFailOver() {
        CountChat a = new CountChat("a", FailureKind.AUTH);
        CountChat b = new CountChat("b", null);
        DefaultAiGateway g = gateway(new AiProperties(), a, b);
        AiException e = assertThrows(AiException.class, () -> g.chat("hi"));
        assertEquals(FailureKind.AUTH, e.getKind());
        assertEquals(1, a.calls);
        assertEquals(0, b.calls);
    }

    @Test
    void stickyLastPrefersPreviouslySuccessful() {
        CountChat a = new CountChat("a", FailureKind.RETRYABLE);
        CountChat b = new CountChat("b", null);
        DefaultAiGateway g = gateway(new AiProperties(), a, b);

        g.chat("first");   // a fails -> b succeeds, last=b(index1)
        g.chat("second");  // start at b -> succeeds without touching a

        assertEquals(1, a.calls);
        assertEquals(2, b.calls);
    }

    @Test
    void pinnedProviderSingleShot() {
        CountChat a = new CountChat("a", FailureKind.RETRYABLE);
        CountChat b = new CountChat("b", null);
        DefaultAiGateway g = gateway(new AiProperties(), a, b);
        // pin a -> a fails, no failover to b
        assertThrows(AiException.class,
                () -> g.chat(ChatRequest.builder().providerId("a").userMessage("hi").build()));
        assertEquals(1, a.calls);
        assertEquals(0, b.calls);
    }

    @Test
    void pinnedUnsupportedProviderThrows() {
        CountEmbed e = new CountEmbed("e");
        DefaultAiGateway g = gateway(new AiProperties(), e);
        assertThrows(AiException.class,
                () -> g.chat(ChatRequest.builder().providerId("e").userMessage("hi").build()));
    }

    @Test
    void embedRoutesToEmbeddingProvider() {
        CountEmbed e = new CountEmbed("e");
        DefaultAiGateway g = gateway(new AiProperties(), e);
        EmbeddingResult r = g.embed(EmbeddingRequest.builder().input("x").build());
        assertEquals(2, r.firstVector().length);
        assertEquals(1, e.calls);
        assertEquals("embed-m", g.embeddingProvider().model());
    }

    @Test
    void emptyChainThrows() {
        DefaultAiGateway g = gateway(new AiProperties());
        assertThrows(AiException.class, () -> g.chat("hi"));
    }
}
