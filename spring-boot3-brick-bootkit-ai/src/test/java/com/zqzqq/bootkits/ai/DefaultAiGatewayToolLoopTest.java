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
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.Role;
import com.zqzqq.bootkits.ai.model.ToolCall;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultAiGatewayToolLoopTest {

    /** 第一次返回 tool_calls(echo)，之后返回最终文本（含工具结果）。 */
    static final class ScriptedChat implements ChatModel {
        final AtomicInteger modelCalls = new AtomicInteger();

        @Override
        public String providerId() {
            return "scripted";
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            modelCalls.incrementAndGet();
            boolean hasTool = request.messages().stream().anyMatch(m -> m.role() == Role.TOOL);
            if (!hasTool) {
                ChatMessage assistant = ChatMessage.assistantToolCalls(
                        List.of(new ToolCall("call_1", "echo", "{\"text\":\"hi\"}")));
                return new ChatResponse("i1", "m", 0, List.of(new ChatChoice(0, assistant, "tool_calls")), null);
            }
            String joined = request.messages().stream().filter(m -> m.role() == Role.TOOL)
                    .map(ChatMessage::content).reduce((a, b) -> a + b).orElse("");
            return new ChatResponse("i2", "m", 0,
                    List.of(new ChatChoice(0, ChatMessage.assistant("final:" + joined), "stop")), null);
        }
    }

    @Test
    void runsToolLoopAndReturnsFinalAnswer() {
        ScriptedChat chatModel = new ScriptedChat();
        AtomicInteger toolHits = new AtomicInteger();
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
                toolHits.incrementAndGet();
                return String.valueOf(arguments.get("text"));
            }
        };
        ToolRegistry toolRegistry = new ToolRegistry(List.of(echo), List.of());
        ProviderRegistry providerRegistry = new ProviderRegistry(List.of((AiProvider) chatModel));
        DefaultAiGateway gateway = new DefaultAiGateway(new ChainResolver(providerRegistry), providerRegistry,
                new AiProperties(), null, toolRegistry);

        ChatResponse response = gateway.chatWithTools(ChatRequest.builder().userMessage("hi").build(), 3);

        assertEquals("final:hi", response.content());
        assertEquals(2, chatModel.modelCalls.get());
        assertEquals(1, toolHits.get());
    }
}
