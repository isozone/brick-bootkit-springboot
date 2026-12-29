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
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StructuredOutputTest {

    /** 返回固定 JSON 文本，并记录收到的 request 以断言 json_mode 生效。 */
    static class JsonChat implements ChatModel {
        ChatRequest last;

        @Override
        public String providerId() {
            return "json";
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            this.last = request;
            return new ChatResponse("i", "m", 0,
                    List.of(new ChatChoice(0, ChatMessage.assistant("{\"n\":7,\"s\":\"ok\"}"), "stop")), null);
        }
    }

    private DefaultAiGateway gateway(JsonChat model) {
        ProviderRegistry reg = new ProviderRegistry(List.of(model));
        return new DefaultAiGateway(new ChainResolver(reg), reg, new AiProperties());
    }

    @Test
    @SuppressWarnings("unchecked")
    void parsesStructuredJson() {
        JsonChat model = new JsonChat();
        Map<String, Object> out = gateway(model).chatStructured(
                ChatRequest.builder().model("m").userMessage("give json").build(), Map.class);
        assertEquals(7, out.get("n"));
        assertEquals("ok", out.get("s"));
        assertEquals(Map.of("type", "json_object"), model.last.responseFormat());
    }

    @Test
    void invalidJsonThrows() {
        JsonChat model = new JsonChat() {
            @Override
            public ChatResponse chat(ChatRequest request) {
                this.last = request;
                return new ChatResponse("i", "m", 0,
                        List.of(new ChatChoice(0, ChatMessage.assistant("not json"), "stop")), null);
            }
        };
        DefaultAiGateway g = gateway(model);
        assertThrows(AiException.class,
                () -> g.chatStructured(ChatRequest.builder().model("m").userMessage("x").build(), Map.class));
    }
}
