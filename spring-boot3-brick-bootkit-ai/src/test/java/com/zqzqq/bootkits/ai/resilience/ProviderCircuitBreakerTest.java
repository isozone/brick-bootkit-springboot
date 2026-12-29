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

package com.zqzqq.bootkits.ai.resilience;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProviderCircuitBreakerTest {

    @Test
    void opensAtThresholdAndSuccessClosesIt() {
        ProviderCircuitBreaker breaker = new ProviderCircuitBreaker(new CircuitBreakerPolicy(2, 60_000L));
        breaker.recordFailure("a");
        assertFalse(breaker.isOpen("a"));
        breaker.recordFailure("a");
        assertTrue(breaker.isOpen("a"));
        breaker.recordSuccess("a");
        assertFalse(breaker.isOpen("a"));
    }

    @Test
    void cooldownAllowsProbe() throws InterruptedException {
        ProviderCircuitBreaker breaker = new ProviderCircuitBreaker(new CircuitBreakerPolicy(1, 1L));
        breaker.recordFailure("a");
        assertTrue(breaker.isOpen("a"));
        Thread.sleep(10L);
        assertFalse(breaker.isOpen("a"));
    }
}
