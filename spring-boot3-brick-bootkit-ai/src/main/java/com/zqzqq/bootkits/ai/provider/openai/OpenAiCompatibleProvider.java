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
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.ContentPart;
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.model.Role;
import com.zqzqq.bootkits.ai.model.ToolCall;
import com.zqzqq.bootkits.ai.model.ToolSpec;
import com.zqzqq.bootkits.ai.model.Usage;
import com.zqzqq.bootkits.ai.spi.Capability;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * OpenAI 兼容 provider：对话 + 向量 + 流式 + tool-use 请求/响应透传。
 * 传输（超时/重试/错误分类/SSE）委托 {@link HttpJsonClient}，本类只做 JSON 组装与解析。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class OpenAiCompatibleProvider implements StreamingChatModel, EmbeddingModel {

    static final String PROVIDER_ID = "openai-compat";

    private final AiProperties.OpenAiCompat cfg;
    private final HttpJsonClient http;
    private final ObjectMapper mapper;

    public OpenAiCompatibleProvider(AiProperties.OpenAiCompat cfg, HttpJsonClient http) {
        this(cfg, http, new ObjectMapper());
    }

    /** 便于测试注入 ObjectMapper。 */
    OpenAiCompatibleProvider(AiProperties.OpenAiCompat cfg, HttpJsonClient http, ObjectMapper mapper) {
        this.cfg = cfg;
        this.http = http;
        this.mapper = mapper;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public String defaultModel() {
        return cfg.getModel();
    }

    @Override
    public String defaultEmbeddingModel() {
        return cfg.getEmbeddingModel();
    }

    @Override
    public Integer dimension() {
        return cfg.getEmbeddingDimension();
    }

    @Override
    public Set<Capability> capabilities() {
        return Set.of(Capability.CHAT, Capability.EMBEDDING, Capability.STREAMING, Capability.TOOL);
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "request 不能为空");
        }
        String url = trimTrailingSlash(cfg.getBaseUrl()) + "/chat/completions";
        String json = http.postJson(url, authHeaders(), writeJson(buildChatBody(request, false)), PROVIDER_ID,
                request.timeout());
        return parseChat(json);
    }

    @Override
    public void stream(ChatRequest request, ChatStreamHandler handler) {
        if (request == null || handler == null) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "request/handler 不能为空");
        }
        String url = trimTrailingSlash(cfg.getBaseUrl()) + "/chat/completions";
        boolean[] completed = {false};
        try {
            http.postSse(url, authHeaders(), writeJson(buildChatBody(request, true)), PROVIDER_ID, line -> {
                if (line == null || !line.startsWith("data:")) {
                    return;
                }
                String payload = line.substring(5).trim();
                if (payload.isEmpty()) {
                    return;
                }
                if ("[DONE]".equals(payload)) {
                    completed[0] = true;
                    handler.onComplete();
                    return;
                }
                handler.onChunk(parseStreamChunk(payload));
            });
            if (!completed[0]) {
                handler.onComplete();
            }
        } catch (AiException e) {
            handler.onError(e);
        }
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        if (request == null || request.inputs().isEmpty()) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "inputs 不能为空");
        }
        String url = trimTrailingSlash(cfg.getBaseUrl()) + "/embeddings";
        String json = http.postJson(url, authHeaders(), writeJson(buildEmbedBody(request)), PROVIDER_ID,
                request.timeout());
        return parseEmbed(json);
    }

    private Map<String, Object> buildChatBody(ChatRequest req, boolean stream) {
        List<Map<String, Object>> msgs = new ArrayList<>();
        for (ChatMessage m : req.messages()) {
            msgs.add(buildMessage(m));
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", isBlank(req.model()) ? cfg.getModel() : req.model());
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
        if (req.tools() != null && !req.tools().isEmpty()) {
            root.put("tools", buildTools(req.tools()));
        }
        if (req.responseFormat() != null) {
            root.put("response_format", req.responseFormat());
        }
        if (stream) {
            root.put("stream", true);
        }
        return root;
    }

    private Map<String, Object> buildMessage(ChatMessage m) {
        Map<String, Object> mm = new LinkedHashMap<>();
        mm.put("role", m.role() != null ? m.role().wireValue() : Role.USER.wireValue());
        if (m.parts() != null && !m.parts().isEmpty()) {
            mm.put("content", m.parts().stream().map(OpenAiCompatibleProvider::toPartMap).toList());
        } else if (m.content() != null) {
            mm.put("content", m.content());
        }
        if (m.name() != null) {
            mm.put("name", m.name());
        }
        if (m.toolCallId() != null) {
            mm.put("tool_call_id", m.toolCallId());
        }
        if (m.toolCalls() != null && !m.toolCalls().isEmpty()) {
            List<Map<String, Object>> tcs = new ArrayList<>();
            for (ToolCall tc : m.toolCalls()) {
                Map<String, Object> fn = new LinkedHashMap<>();
                fn.put("name", tc.name());
                fn.put("arguments", tc.arguments());
                Map<String, Object> one = new LinkedHashMap<>();
                one.put("id", tc.id());
                one.put("type", "function");
                one.put("function", fn);
                tcs.add(one);
            }
            mm.put("tool_calls", tcs);
        }
        return mm;
    }

    private static Map<String, Object> toPartMap(ContentPart part) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", part.type());
        if (part.text() != null) {
            m.put("text", part.text());
        }
        if (part.imageUrl() != null) {
            Map<String, Object> iu = new LinkedHashMap<>();
            iu.put("url", part.imageUrl().url());
            if (part.imageUrl().detail() != null) {
                iu.put("detail", part.imageUrl().detail());
            }
            m.put("image_url", iu);
        }
        return m;
    }

    private List<Map<String, Object>> buildTools(List<ToolSpec> tools) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ToolSpec t : tools) {
            Map<String, Object> fn = new LinkedHashMap<>();
            fn.put("name", t.name());
            fn.put("description", t.description());
            if (t.parametersSchema() != null) {
                fn.put("parameters", t.parametersSchema());
            }
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("type", "function");
            one.put("function", fn);
            out.add(one);
        }
        return out;
    }

    private Map<String, Object> buildEmbedBody(EmbeddingRequest req) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", isBlank(req.model()) ? cfg.getEmbeddingModel() : req.model());
        root.put("input", req.inputs());
        if (cfg.getEmbeddingDimension() != null) {
            root.put("dimensions", cfg.getEmbeddingDimension());
        }
        if (req.user() != null) {
            root.put("user", req.user());
        }
        return root;
    }

    private ChatResponse parseChat(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            List<ChatChoice> choices = new ArrayList<>();
            for (JsonNode c : root.path("choices")) {
                choices.add(new ChatChoice(c.path("index").asInt(0), parseMessage(c.path("message")),
                        c.hasNonNull("finish_reason") ? c.get("finish_reason").asText() : null));
            }
            JsonNode u = root.path("usage");
            Usage usage = u.isMissingNode() ? null : new Usage(
                    u.path("prompt_tokens").asInt(0), u.path("completion_tokens").asInt(0), u.path("total_tokens").asInt(0));
            return new ChatResponse(text(root, "id"), text(root, "model"), root.path("created").asLong(0L), choices, usage);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析对话响应失败", e);
        }
    }

    private ChatMessage parseMessage(JsonNode msg) {
        Role role = Role.fromWire(msg.path("role").asText("assistant"));
        String content = msg.hasNonNull("content") ? msg.get("content").asText() : null;
        String name = msg.hasNonNull("name") ? msg.get("name").asText() : null;
        List<ToolCall> toolCalls = null;
        JsonNode tcs = msg.path("tool_calls");
        if (tcs.isArray() && tcs.size() > 0) {
            toolCalls = new ArrayList<>();
            for (JsonNode t : tcs) {
                JsonNode fn = t.path("function");
                toolCalls.add(new ToolCall(t.path("id").asText(null), fn.path("name").asText(null),
                        fn.path("arguments").asText(null)));
            }
        }
        return new ChatMessage(role, content, name, toolCalls, null);
    }

    private ChatChunk parseStreamChunk(String payload) {
        try {
            JsonNode root = mapper.readTree(payload);
            JsonNode ch = root.path("choices").path(0);
            JsonNode delta = ch.path("delta");
            String content = delta.path("content").asText("");
            String finish = ch.hasNonNull("finish_reason") ? ch.get("finish_reason").asText() : null;
            if (finish != null) {
                return new ChatChunk(content.isEmpty() ? null : content, finish, true);
            }
            return ChatChunk.delta(content);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析流式块失败", e);
        }
    }

    private EmbeddingResult parseEmbed(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            List<Embedding> embeddings = new ArrayList<>();
            for (JsonNode d : root.path("data")) {
                JsonNode vec = d.path("embedding");
                float[] arr = new float[vec.size()];
                for (int i = 0; i < vec.size(); i++) {
                    arr[i] = (float) vec.get(i).asDouble();
                }
                embeddings.add(new Embedding(d.path("index").asInt(embeddings.size()), arr));
            }
            JsonNode u = root.path("usage");
            Usage usage = u.isMissingNode() ? null
                    : new Usage(u.path("prompt_tokens").asInt(0), 0, u.path("total_tokens").asInt(0));
            return new EmbeddingResult(text(root, "model"), embeddings, usage);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析向量响应失败", e);
        }
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "序列化请求失败", e);
        }
    }

    private Map<String, String> authHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer " + cfg.getApiKey());
        return headers;
    }

    private static String text(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String trimTrailingSlash(String url) {
        return url == null ? "" : url.replaceAll("/+$", "");
    }
}
