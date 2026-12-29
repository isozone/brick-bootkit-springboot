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

package com.zqzqq.bootkits.ai.provider.openai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.Role;
import com.zqzqq.bootkits.ai.model.Usage;
import com.zqzqq.bootkits.ai.spi.AiChatProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容 Chat Completions provider：POST {baseUrl}/chat/completions。
 * 使用 JDK17 内置 {@link HttpClient}，无额外第三方 HTTP 依赖。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class OpenAiCompatibleChatProvider implements AiChatProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleChatProvider.class);
    private static final String PROVIDER_ID = "openai-compat";
    private static final int MAX_BODY_LOG = 500;

    private final AiProperties.OpenAiCompat cfg;
    private final Duration timeout;
    private final int maxRetries;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public OpenAiCompatibleChatProvider(AiProperties.OpenAiCompat cfg, Duration timeout,
                                        int maxRetries, ObjectMapper mapper) {
        this(cfg, timeout, maxRetries, mapper,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }

    /** 便于测试注入 HttpClient 的构造。 */
    OpenAiCompatibleChatProvider(AiProperties.OpenAiCompat cfg, Duration timeout, int maxRetries,
                                 ObjectMapper mapper, HttpClient http) {
        this.cfg = cfg;
        this.timeout = timeout == null ? Duration.ofSeconds(30) : timeout;
        this.maxRetries = Math.max(0, maxRetries);
        this.mapper = mapper;
        this.http = http;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null || request.model() == null) {
            throw new AiException(PROVIDER_ID, "请求或 model 不能为空");
        }
        String url = cfg.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        String body;
        try {
            body = buildRequestBody(request);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, "构造请求体失败", e);
        }

        int attempt = 0;
        while (true) {
            try {
                HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(url))
                        .timeout(timeout)
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + cfg.getApiKey())
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> resp = http.send(httpRequest,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = resp.statusCode();
                if (status >= 200 && status < 300) {
                    return parse(resp.body());
                }
                boolean retriable = status == 429 || status >= 500;
                if (retriable && attempt < maxRetries) {
                    attempt++;
                    log.debug("AI 调用 status={}，第 {} 次重试", status, attempt);
                    sleepQuietly(backoff(attempt));
                    continue;
                }
                throw new AiException(PROVIDER_ID,
                        "AI 调用失败, status=" + status + ", body=" + truncate(resp.body()));
            } catch (IOException e) {
                if (attempt < maxRetries) {
                    attempt++;
                    log.debug("AI 调用网络异常，第 {} 次重试: {}", attempt, e.getMessage());
                    sleepQuietly(backoff(attempt));
                    continue;
                }
                throw new AiException(PROVIDER_ID, "AI 调用网络错误: " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AiException(PROVIDER_ID, "AI 调用被中断", e);
            }
        }
    }

    private String buildRequestBody(ChatRequest req) throws JsonProcessingException {
        List<Map<String, Object>> msgs = new ArrayList<>();
        for (ChatMessage m : req.messages()) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("role", m.role() != null ? m.role().wireValue() : Role.USER.wireValue());
            mm.put("content", m.content() == null ? "" : m.content());
            if (m.name() != null) {
                mm.put("name", m.name());
            }
            msgs.add(mm);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", req.model());
        root.put("messages", msgs);
        if (req.temperature() != null) {
            root.put("temperature", req.temperature());
        }
        if (req.maxTokens() != null) {
            root.put("max_tokens", req.maxTokens());
        }
        if (req.topP() != null) {
            root.put("top_p", req.topP());
        }
        if (req.stop() != null && !req.stop().isEmpty()) {
            root.put("stop", req.stop());
        }
        if (req.user() != null) {
            root.put("user", req.user());
        }
        return mapper.writeValueAsString(root);
    }

    private ChatResponse parse(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            List<ChatChoice> choices = new ArrayList<>();
            for (JsonNode c : root.path("choices")) {
                JsonNode msg = c.path("message");
                Role role = Role.fromWire(msg.path("role").asText("assistant"));
                String content = msg.path("content").asText("");
                String name = msg.hasNonNull("name") ? msg.get("name").asText() : null;
                String finish = c.hasNonNull("finish_reason") ? c.get("finish_reason").asText() : null;
                choices.add(new ChatChoice(c.path("index").asInt(0), new ChatMessage(role, content, name), finish));
            }
            JsonNode u = root.path("usage");
            Usage usage = u.isMissingNode() ? null : new Usage(
                    u.path("prompt_tokens").asInt(0),
                    u.path("completion_tokens").asInt(0),
                    u.path("total_tokens").asInt(0));
            return new ChatResponse(text(root, "id"), text(root, "model"),
                    root.path("created").asLong(0L), choices, usage);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, "解析 AI 响应失败", e);
        }
    }

    private static String text(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private static long backoff(int attempt) {
        return Math.min(1000L, 200L * attempt);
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
