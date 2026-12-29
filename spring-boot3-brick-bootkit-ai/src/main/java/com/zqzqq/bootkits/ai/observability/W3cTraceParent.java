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

import java.util.Optional;

/**
 * W3C Trace Context（{@code traceparent}）解析器。
 * 形如 {@code 00-<32hex traceId>-<16hex spanId>-<2hex flags>}。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public record W3cTraceParent(String version, String traceId, String spanId, String flags) {

    private static final String NULL_TRACE_ID = "0".repeat(32);

    public static Optional<W3cTraceParent> parse(String header) {
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }
        String[] parts = header.trim().split("-");
        if (parts.length < 4) {
            return Optional.empty();
        }
        String traceId = parts[1];
        String spanId = parts[2];
        if (traceId.length() != 32 || spanId.length() != 16
                || !isLowerHex(traceId) || !isLowerHex(spanId)
                || NULL_TRACE_ID.equals(traceId)) {
            return Optional.empty();
        }
        return Optional.of(new W3cTraceParent(parts[0], traceId, spanId, parts[3]));
    }

    private static boolean isLowerHex(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
