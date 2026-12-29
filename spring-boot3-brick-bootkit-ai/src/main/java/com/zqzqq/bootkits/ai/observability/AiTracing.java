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

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

import java.util.function.Supplier;

/**
 * AI 调用分布式追踪。基于 Micrometer Observation API（供应商无关）：应用接入
 * {@code micrometer-tracing-bridge-otel} 后即产出 OpenTelemetry span。{@link ObservationRegistry}
 * 缺失时为无害直通（不建 span、不抛错）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class AiTracing {

    private final ObservationRegistry registry;

    public AiTracing(ObservationRegistry registry) {
        this.registry = registry;
    }

    public <T> T observe(String capability, Supplier<T> body) {
        return observe(capability, null, body);
    }

    /**
     * 带上游 traceparent（W3C）的观测。缺 registry 时直通；否则把 traceparent 作为高基数标签挂上，
     * 由后端（如 micrometer-tracing-bridge-otel）据此关联跨进程链路（Electron ↔ Java）。
     */
    public <T> T observe(String capability, String traceparent, Supplier<T> body) {
        if (registry == null) {
            return body.get();
        }
        Observation observation = Observation.createNotStarted("brick.ai.request", registry)
                .lowCardinalityKeyValue("capability", capability);
        if (traceparent != null && !traceparent.isBlank()) {
            observation.highCardinalityKeyValue("traceparent", traceparent);
            W3cTraceParent.parse(traceparent).ifPresent(tp -> {
                observation.lowCardinalityKeyValue("traceId", tp.traceId());
                observation.lowCardinalityKeyValue("spanId", tp.spanId());
            });
        }
        return observation.observe(body);
    }
}
