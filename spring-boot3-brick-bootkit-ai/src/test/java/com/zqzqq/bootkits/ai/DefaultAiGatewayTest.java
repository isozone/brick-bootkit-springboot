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
import com.zqzqq.bootkits.ai.spi.AiChatProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefaultAiGatewayTest {

    private AiChatProvider fake(String id, String reply) {
        return new AiChatProvider() {
            @Override
            public String providerId() {
                return id;
            }

            @Override
            public ChatResponse chat(ChatRequest request) {
                return new ChatResponse("x", request.model(), 0,
                        List.of(new ChatChoice(0, ChatMessage.assistant(reply), "stop")), null);
            }
        };
    }

    private AiProperties props(String provider, String fallback) {
        AiProperties p = new AiProperties();
        p.setProvider(provider);
        p.setModel("m-default");
        p.setFallbackProvider(fallback);
        return p;
    }

    @Test
    void routesAndFillsDefaultModel() {
        DefaultAiGateway g = new DefaultAiGateway(List.of(fake("a", "R")), props("a", null));
        ChatResponse r = g.chat(ChatRequest.builder().userMessage("hi").build());
        assertEquals("R", r.content());
        assertEquals("m-default", r.model());
        assertEquals("a", g.current().providerId());
    }

    @Test
    void requestModelOverridesDefault() {
        DefaultAiGateway g = new DefaultAiGateway(List.of(fake("a", "R")), props("a", null));
        ChatResponse r = g.chat(ChatRequest.builder().model("custom").userMessage("hi").build());
        assertEquals("custom", r.model());
    }

    @Test
    void fallsBackWhenPrimaryMissing() {
        DefaultAiGateway g = new DefaultAiGateway(List.of(fake("b", "BR")), props("a", "b"));
        assertEquals("BR", g.chat("hi").content());
        assertEquals("b", g.current().providerId());
    }

    @Test
    void missingProviderThrows() {
        DefaultAiGateway g = new DefaultAiGateway(List.of(fake("a", "A")), props("zzz", null));
        assertThrows(AiException.class, () -> g.chat("hi"));
        assertThrows(AiException.class, g::current);
    }

    @Test
    void nullRequestThrows() {
        DefaultAiGateway g = new DefaultAiGateway(List.of(fake("a", "R")), props("a", null));
        assertThrows(AiException.class, () -> g.chat((ChatRequest) null));
    }
}
