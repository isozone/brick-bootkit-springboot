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

package com.zqzqq.bootkits.ai.transport;

import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 共享 JSON over HTTP 传输层：连接池、超时、按 {@link FailureKind} 分类、退避+jitter 重试。
 * 使用 JDK17 内置 {@link HttpClient}，无第三方 HTTP 依赖。跨 provider 降级由门面负责，此处只做同 provider 重试。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class HttpJsonClient {

    private static final int MAX_BODY_LOG = 500;

    private final HttpClient http;
    private final Duration timeout;
    private final int maxRetries;

    public HttpJsonClient(Duration timeout, int maxRetries) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), timeout, maxRetries);
    }

    /** 便于测试注入 HttpClient。 */
    public HttpJsonClient(HttpClient http, Duration timeout, int maxRetries) {
        this.http = http;
        this.timeout = timeout == null ? Duration.ofSeconds(30) : timeout;
        this.maxRetries = Math.max(0, maxRetries);
    }

    /**
     * 发送 JSON POST，成功返回响应体字符串；失败抛 {@link AiException}（带 {@link FailureKind}）。
     */
    public String postJson(String url, Map<String, String> headers, String jsonBody, String providerId) {
        return postJson(url, headers, jsonBody, providerId, null);
    }

    /** 带 per-request 超时覆盖的 POST（{@code requestTimeout} 为空则用传输层默认）。 */
    public String postJson(String url, Map<String, String> headers, String jsonBody, String providerId,
                           Duration requestTimeout) {
        Duration eff = requestTimeout != null ? requestTimeout : timeout;
        int attempt = 0;
        while (true) {
            try {
                HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                        .timeout(eff)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
                if (headers != null) {
                    headers.forEach(builder::header);
                }
                HttpResponse<String> resp = http.send(builder.build(),
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = resp.statusCode();
                if (status >= 200 && status < 300) {
                    return resp.body();
                }
                FailureKind kind = classify(status);
                if (kind.retryable() && attempt < maxRetries) {
                    attempt++;
                    sleepQuietly(retryAfterMillis(resp, attempt));
                    continue;
                }
                throw new AiException(providerId, kind,
                        "HTTP " + status + ", body=" + truncate(resp.body()));
            } catch (IOException e) {
                if (attempt < maxRetries) {
                    attempt++;
                    sleepQuietly(backoff(attempt));
                    continue;
                }
                throw new AiException(providerId, FailureKind.RETRYABLE, "网络错误: " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AiException(providerId, FailureKind.INTERRUPTED, "调用被中断", e);
            }
        }
    }

    /**
     * SSE 流式 POST：逐行回调（每行一条 SSE 文本）。非 2xx 或网络错误抛 {@link AiException}；
     * 流已开始后不再重试（避免半程重复输出）。
     */
    public void postSse(String url, Map<String, String> headers, String jsonBody, String providerId,
                        Consumer<String> lineConsumer) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        if (headers != null) {
            headers.forEach(builder::header);
        }
        try {
            HttpResponse<Stream<String>> resp = http.send(builder.build(), HttpResponse.BodyHandlers.ofLines());
            int status = resp.statusCode();
            if (status < 200 || status >= 300) {
                throw new AiException(providerId, classify(status), "HTTP " + status);
            }
            try (Stream<String> lines = resp.body()) {
                lines.forEach(lineConsumer);
            }
        } catch (IOException e) {
            throw new AiException(providerId, FailureKind.RETRYABLE, "流式调用网络错误: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException(providerId, FailureKind.INTERRUPTED, "流式调用被中断", e);
        }
    }

    /**
     * NDJSON 流式 POST：逐行回调（每行一条 JSON，如 ollama /api/chat 流式）。非 2xx/网络错误抛 AiException。
     */
    public void postNdjson(String url, Map<String, String> headers, String jsonBody, String providerId,
                           Consumer<String> lineConsumer) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Accept", "application/x-ndjson")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        if (headers != null) {
            headers.forEach(builder::header);
        }
        try {
            HttpResponse<Stream<String>> resp = http.send(builder.build(), HttpResponse.BodyHandlers.ofLines());
            int status = resp.statusCode();
            if (status < 200 || status >= 300) {
                throw new AiException(providerId, classify(status), "HTTP " + status);
            }
            try (Stream<String> lines = resp.body()) {
                lines.forEach(lineConsumer);
            }
        } catch (IOException e) {
            throw new AiException(providerId, FailureKind.RETRYABLE, "NDJSON 流式调用网络错误: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException(providerId, FailureKind.INTERRUPTED, "NDJSON 流式调用被中断", e);
        }
    }

    /** 按 HTTP 状态码分类失败。 */
    public static FailureKind classify(int status) {
        if (status == 401 || status == 403) {
            return FailureKind.AUTH;
        }
        if (status == 408 || status == 409 || status == 425 || status == 429 || status >= 500) {
            return FailureKind.RETRYABLE;
        }
        return FailureKind.CLIENT;
    }

    private static long backoff(int attempt) {
        long base = Math.min(1000L, 200L * attempt);
        return base + ThreadLocalRandom.current().nextLong(50L);
    }

    /** 尊重 Retry-After（仅数字秒），否则退回指数退避；上限 5s。 */
    private static long retryAfterMillis(HttpResponse<String> resp, int attempt) {
        try {
            Optional<String> ra = resp.headers().firstValue("Retry-After");
            if (ra.isPresent()) {
                String v = ra.get().trim();
                if (!v.isEmpty() && v.chars().allMatch(Character::isDigit)) {
                    return Math.min(5000L, Long.parseLong(v) * 1000L);
                }
            }
        } catch (RuntimeException ignore) {
            // 头不可用时忽略
        }
        return backoff(attempt);
    }

    private static void sleepQuietly(long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= MAX_BODY_LOG ? s : s.substring(0, MAX_BODY_LOG) + "...";
    }
}
