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
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefaultAiGatewayStreamTest {

    static final class FakeStream implements StreamingChatModel {
        final String id;
        final boolean boom;

        FakeStream(String id, boolean boom) {
            this.id = id;
            this.boom = boom;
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
        public ChatResponse chat(ChatRequest request) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void stream(ChatRequest request, ChatStreamHandler handler) {
            if (boom) {
                throw new AiException(id, com.zqzqq.bootkits.ai.exception.FailureKind.RETRYABLE, "stream fail");
            }
            handler.onChunk(ChatChunk.delta("ab"));
            handler.onComplete();
        }
    }

    private DefaultAiGateway gateway(Object... providers) {
        List<com.zqzqq.bootkits.ai.spi.AiProvider> list =
                List.of(providers).stream().map(p -> (com.zqzqq.bootkits.ai.spi.AiProvider) p).toList();
        ProviderRegistry reg = new ProviderRegistry(list);
        return new DefaultAiGateway(new ChainResolver(reg), reg, new AiProperties());
    }

    @Test
    void routesToStreamingProvider() {
        List<String> acc = new ArrayList<>();
        gateway(new FakeStream("s", false)).chatStream(
                ChatRequest.builder().userMessage("hi").build(),
                new ChatStreamHandler() {
                    @Override
                    public void onChunk(ChatChunk c) {
                        if (c.content() != null) {
                            acc.add(c.content());
                        }
                    }
                });
        assertEquals(List.of("ab"), acc);
    }

    @Test
    void throwsWhenNoStreamingProvider() {
        assertThrows(AiException.class, () -> gateway().chatStream(
                ChatRequest.builder().userMessage("hi").build(), new ChatStreamHandler() {
                    @Override
                    public void onChunk(ChatChunk c) {
                    }
                }));
    }
}
