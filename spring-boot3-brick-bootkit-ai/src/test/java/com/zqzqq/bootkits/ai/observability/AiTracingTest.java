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

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiTracingTest {

    @Test
    void nullRegistryPassesThrough() {
        AtomicInteger ran = new AtomicInteger();
        int result = new AiTracing(null).observe("CHAT", () -> {
            ran.incrementAndGet();
            return 42;
        });
        assertEquals(42, result);
        assertEquals(1, ran.get());
    }

    @Test
    void realRegistryObservesBody() {
        AtomicInteger ran = new AtomicInteger();
        int result = new AiTracing(ObservationRegistry.create()).observe("EMBEDDING", () -> {
            ran.incrementAndGet();
            return 7;
        });
        assertEquals(7, result);
        assertEquals(1, ran.get());
    }

    @Test
    void observeWithTraceparentReturnsBody() {
        int result = new AiTracing(io.micrometer.observation.ObservationRegistry.create())
                .observe("mcp.request", "00-0123456789abcdef0123456789abcdef-0123456789abcdef-01", () -> 9);
        assertEquals(9, result);
    }
}
