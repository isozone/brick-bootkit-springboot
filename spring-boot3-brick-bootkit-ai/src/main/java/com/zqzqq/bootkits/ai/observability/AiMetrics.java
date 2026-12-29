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

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.time.Duration;

/**
 * AI 调用指标。{@link MeterRegistry} 缺失时为无害空实现（不抛错）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class AiMetrics {

    private final MeterRegistry registry;

    public AiMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void record(String capability, String provider, String outcome, long millis) {
        if (registry == null) {
            return;
        }
        Timer.builder("brick.ai.request")
                .description("AI provider 调用耗时与结果")
                .tag("capability", capability)
                .tag("provider", provider)
                .tag("outcome", outcome)
                .register(registry)
                .record(Duration.ofMillis(Math.max(0, millis)));
    }

    public void recordFailover(String capability) {
        if (registry == null) {
            return;
        }
        Counter.builder("brick.ai.failover")
                .description("跨 provider 降级次数")
                .tag("capability", capability)
                .register(registry)
                .increment();
    }

    /** token 用量记账：按 provider/model 累计 prompt/completion/total。 */
    public void recordUsage(String provider, String model, int promptTokens, int completionTokens, int totalTokens) {
        if (registry == null) {
            return;
        }
        countTokens(provider, model, "prompt", promptTokens);
        countTokens(provider, model, "completion", completionTokens);
        countTokens(provider, model, "total", totalTokens);
    }

    private void countTokens(String provider, String model, String type, int amount) {
        if (amount <= 0) {
            return;
        }
        Counter.builder("brick.ai.tokens")
                .description("token 用量")
                .tag("provider", provider)
                .tag("model", model == null ? "unknown" : model)
                .tag("type", type)
                .register(registry)
                .increment(amount);
    }

    /** 成本记账（USD）。 */
    public void recordCost(String provider, String model, double usd) {
        if (registry == null || usd <= 0) {
            return;
        }
        Counter.builder("brick.ai.cost")
                .description("调用成本(USD)")
                .tag("provider", provider)
                .tag("model", model == null ? "unknown" : model)
                .tag("currency", "USD")
                .register(registry)
                .increment(usd);
    }
}
