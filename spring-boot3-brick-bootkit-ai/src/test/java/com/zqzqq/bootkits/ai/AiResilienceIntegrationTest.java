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
import com.zqzqq.bootkits.ai.resilience.CircuitBreakerPolicy;
import com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiResilienceIntegrationTest {

    @Test
    void openedProviderIsSkippedOnNextCall() {
        ChatStub broken = new ChatStub("broken", true);
        ChatStub healthy = new ChatStub("healthy", false);
        ProviderRegistry registry = new ProviderRegistry(List.of(broken, healthy));
        ProviderCircuitBreaker breaker = new ProviderCircuitBreaker(new CircuitBreakerPolicy(1, 60_000L));
        AiProperties props = new AiProperties();
        AiProperties.Failover failover = new AiProperties.Failover();
        failover.setStrategy(AiProperties.FailoverStrategy.FIRST);
        props.setFailover(failover);
        DefaultAiGateway gateway = new DefaultAiGateway(new ChainResolver(registry), registry, props,
                null, null, null, null, breaker);
        gateway.chat("first");
        gateway.chat("second");
        assertEquals(1, broken.calls);
        assertEquals(2, healthy.calls);
        assertTrue(breaker.isOpen("broken"));
    }

    @Test
    void toolLoopPreservesPerRequestTimeout() {
        List<Duration> timeouts = new ArrayList<>();
        ChatModel model = new ChatModel() {
            private int calls;

            @Override
            public String providerId() {
                return "tools";
            }

            @Override
            public String defaultModel() {
                return "m";
            }

            @Override
            public ChatResponse chat(ChatRequest request) {
                timeouts.add(request.timeout());
                calls++;
                String content = calls == 1 ? null : "done";
                List<ChatChoice> choices = calls == 1
                        ? List.of(new ChatChoice(0, ChatMessage.assistantToolCalls(List.of(
                                new com.zqzqq.bootkits.ai.model.ToolCall("1", "echo", "{}"))), "tool_calls"))
                        : List.of(new ChatChoice(0, ChatMessage.assistant(content), "stop"));
                return new ChatResponse("id", "m", calls, choices, null);
            }
        };
        ProviderRegistry registry = new ProviderRegistry(List.of(model));
        ToolCallback echo = new ToolCallback() {
            @Override
            public String name() {
                return "echo";
            }

            @Override
            public String description() {
                return "echo";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return "ok";
            }
        };
        DefaultAiGateway gateway = new DefaultAiGateway(new ChainResolver(registry), registry, new AiProperties(),
                null, new ToolRegistry(List.of(echo), List.of()), null, null, null);
        Duration timeout = Duration.ofSeconds(7);
        gateway.chatWithTools(ChatRequest.builder().userMessage("go").timeout(timeout).build(), 2);
        assertEquals(List.of(timeout, timeout), timeouts);
    }

    @Test
    void gatewayShardsLargeEmbeddingRequests() {
        List<Integer> batches = new ArrayList<>();
        EmbeddingModel model = new EmbeddingModel() {
            @Override
            public String providerId() {
                return "embed";
            }

            @Override
            public String defaultModel() {
                return "m";
            }

            @Override
            public String defaultEmbeddingModel() {
                return "e";
            }

            @Override
            public EmbeddingResult embed(EmbeddingRequest request) {
                batches.add(request.inputs().size());
                List<Embedding> values = new ArrayList<>();
                for (int i = 0; i < request.inputs().size(); i++) {
                    values.add(new Embedding(i, new float[]{1F, 2F}));
                }
                return new EmbeddingResult("e", values, null);
            }
        };
        ProviderRegistry registry = new ProviderRegistry(List.of(model));
        DefaultAiGateway gateway = new DefaultAiGateway(new ChainResolver(registry), registry, new AiProperties());
        List<String> inputs = new ArrayList<>();
        for (int i = 0; i < 130; i++) {
            inputs.add("input-" + i);
        }
        EmbeddingResult result = gateway.embed(EmbeddingRequest.builder().inputs(inputs).build());
        assertEquals(List.of(64, 64, 2), batches);
        assertEquals(130, result.embeddings().size());
    }

    private static final class ChatStub implements ChatModel {
        private final String id;
        private final boolean fail;
        private int calls;

        private ChatStub(String id, boolean fail) {
            this.id = id;
            this.fail = fail;
        }

        @Override
        public String providerId() {
            return id;
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public Set<com.zqzqq.bootkits.ai.spi.Capability> capabilities() {
            return Set.of(com.zqzqq.bootkits.ai.spi.Capability.CHAT);
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            calls++;
            if (fail) {
                throw new AiException(id, FailureKind.RETRYABLE, "broken");
            }
            return new ChatResponse("id", "m", calls,
                    List.of(new ChatChoice(0, ChatMessage.assistant("ok"), "stop")), null);
        }
    }
}
