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

package com.zqzqq.bootkits.ai.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiMetricsTest {

    @Test
    void recordsTimerAndCounter() {
        SimpleMeterRegistry reg = new SimpleMeterRegistry();
        AiMetrics metrics = new AiMetrics(reg);
        metrics.record("CHAT", "openai-compat", "ok", 12);
        metrics.recordFailover("CHAT");

        assertNotNull(reg.find("brick.ai.request").tag("outcome", "ok").timer());
        assertEquals(1, reg.get("brick.ai.request").tag("outcome", "ok").timer().count());
        assertEquals(1.0, reg.get("brick.ai.failover").counter().count());
    }

    @Test
    void nullRegistryIsNoOp() {
        AiMetrics metrics = new AiMetrics(null);
        metrics.record("CHAT", "p", "ok", 5);
        metrics.recordFailover("CHAT");
        metrics.recordUsage("p", "m", 5, 2, 7);
    }

    @Test
    void recordsTokenUsage() {
        io.micrometer.core.instrument.simple.SimpleMeterRegistry reg =
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry();
        new AiMetrics(reg).recordUsage("openai-compat", "gpt-4o-mini", 5, 2, 7);
        assertEquals(5.0, reg.get("brick.ai.tokens").tag("type", "prompt").counter().count());
        assertEquals(7.0, reg.get("brick.ai.tokens").tag("type", "total").counter().count());
    }

    @Test
    void recordsCost() {
        io.micrometer.core.instrument.simple.SimpleMeterRegistry reg =
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry();
        new AiMetrics(reg).recordCost("openai-compat", "gpt-4o-mini", 0.00012);
        assertTrue(reg.get("brick.ai.cost").tag("currency", "USD").counter().count() > 0);
    }
}
