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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按 provider 的简易熔断器：连续可重试失败达阈值后短路一段时间；成功即复位；冷却后半开重试。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ProviderCircuitBreaker {

    private static final class State {
        int failures;
        volatile long openUntilMs;
    }

    private final CircuitBreakerPolicy policy;
    private final Map<String, State> states = new ConcurrentHashMap<>();

    public ProviderCircuitBreaker() {
        this(CircuitBreakerPolicy.defaults());
    }

    public ProviderCircuitBreaker(CircuitBreakerPolicy policy) {
        this.policy = policy;
    }

    public boolean isOpen(String providerId) {
        State s = states.get(providerId);
        return s != null && System.currentTimeMillis() < s.openUntilMs;
    }

    public void recordSuccess(String providerId) {
        states.remove(providerId);
    }

    public void recordFailure(String providerId) {
        State s = states.computeIfAbsent(providerId, k -> new State());
        s.failures++;
        if (s.failures >= policy.openAfterFailures()) {
            s.openUntilMs = System.currentTimeMillis() + policy.cooldownMillis();
            s.failures = 0;
        }
    }
}
