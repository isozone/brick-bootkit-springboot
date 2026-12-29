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

/**
 * 熔断策略参数（默认值可用 bean 覆盖，不引入新配置字段）。
 *
 * @param openAfterFailures 连续多少次可重试失败后熔断
 * @param cooldownMillis    熔断冷却时长（ms），到期后半开重试
 * @author brick-bootkit
 * @since 4.1.0
 */
public record CircuitBreakerPolicy(int openAfterFailures, long cooldownMillis) {

    public CircuitBreakerPolicy {
        if (openAfterFailures <= 0) {
            openAfterFailures = 3;
        }
        if (cooldownMillis <= 0) {
            cooldownMillis = 15_000L;
        }
    }

    public static CircuitBreakerPolicy defaults() {
        return new CircuitBreakerPolicy(3, 15_000L);
    }
}
