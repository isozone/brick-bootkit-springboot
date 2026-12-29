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
import com.zqzqq.bootkits.ai.model.Usage;
import com.zqzqq.bootkits.ai.observability.AiMetrics;
import com.zqzqq.bootkits.ai.observability.DefaultCostEstimator;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayCostWiringTest {

    static final class PricedChat implements ChatModel {
        @Override
        public String providerId() {
            return "openai-compat";
        }

        @Override
        public String defaultModel() {
            return "gpt-4o-mini";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            return new ChatResponse("i", "gpt-4o-mini", 0,
                    List.of(new ChatChoice(0, ChatMessage.assistant("ok"), "stop")), new Usage(5, 2, 7));
        }
    }

    @Test
    void recordsTokensAndCost() {
        SimpleMeterRegistry meter = new SimpleMeterRegistry();
        ProviderRegistry reg = new ProviderRegistry(List.of(new PricedChat()));
        DefaultAiGateway gateway = new DefaultAiGateway(new ChainResolver(reg), reg, new AiProperties(),
                new AiMetrics(meter), null, null, new DefaultCostEstimator());

        gateway.chat("hi");

        assertEquals(5.0, meter.get("brick.ai.tokens").tag("type", "prompt").counter().count());
        assertTrue(meter.get("brick.ai.cost").tag("provider", "openai-compat").counter().count() > 0);
    }
}
