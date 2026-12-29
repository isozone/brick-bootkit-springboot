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

package com.zqzqq.bootkits.ai.provider.ollama;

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
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.model.Role;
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
 * Ollama provider：对话（/api/chat）、向量（/api/embed）、流式（NDJSON）。默认不启用，
 * 通过 {@code plugin.ai.ollama.enabled=true} 装配。复用 {@link HttpJsonClient}。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class OllamaProvider implements StreamingChatModel, EmbeddingModel {

    static final String PROVIDER_ID = "ollama";

    private final AiProperties.OllamaCompat cfg;
    private final HttpJsonClient http;
    private final ObjectMapper mapper;

    public OllamaProvider(AiProperties.OllamaCompat cfg, HttpJsonClient http) {
        this(cfg, http, new ObjectMapper());
    }

    OllamaProvider(AiProperties.OllamaCompat cfg, HttpJsonClient http, ObjectMapper mapper) {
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
    public Set<Capability> capabilities() {
        return Set.of(Capability.CHAT, Capability.EMBEDDING, Capability.STREAMING);
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "request 不能为空");
        }
        String url = trim(cfg.getBaseUrl()) + "/api/chat";
        String json = http.postJson(url, null, writeJson(chatBody(request, false)), PROVIDER_ID, request.timeout());
        return parseChat(json);
    }

    @Override
    public void stream(ChatRequest request, ChatStreamHandler handler) {
        if (request == null || handler == null) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "request/handler 不能为空");
        }
        String url = trim(cfg.getBaseUrl()) + "/api/chat";
        try {
            http.postNdjson(url, null, writeJson(chatBody(request, true)), PROVIDER_ID, line -> {
                if (line == null || line.isBlank()) {
                    return;
                }
                try {
                    JsonNode node = mapper.readTree(line);
                    String content = node.path("message").path("content").asText("");
                    if (!content.isEmpty()) {
                        handler.onChunk(ChatChunk.delta(content));
                    }
                    if (node.path("done").asBoolean(false)) {
                        handler.onChunk(ChatChunk.finish("stop"));
                    }
                } catch (JsonProcessingException e) {
                    throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析 ollama 流式块失败", e);
                }
            });
            handler.onComplete();
        } catch (AiException e) {
            handler.onError(e);
        }
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        if (request == null || request.inputs().isEmpty()) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "inputs 不能为空");
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", isBlank(request.model()) ? cfg.getEmbeddingModel() : request.model());
        root.put("input", request.inputs());
        String url = trim(cfg.getBaseUrl()) + "/api/embed";
        String json = http.postJson(url, null, writeJson(root), PROVIDER_ID, request.timeout());
        return parseEmbed(json);
    }

    private Map<String, Object> chatBody(ChatRequest request, boolean stream) {
        List<Map<String, Object>> msgs = new ArrayList<>();
        for (ChatMessage m : request.messages()) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("role", m.role() != null ? m.role().wireValue() : Role.USER.wireValue());
            mm.put("content", m.content() == null ? "" : m.content());
            msgs.add(mm);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", isBlank(request.model()) ? cfg.getModel() : request.model());
        root.put("messages", msgs);
        root.put("stream", stream);
        return root;
    }

    private ChatResponse parseChat(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode msg = root.path("message");
            String content = msg.hasNonNull("content") ? msg.get("content").asText() : "";
            List<ChatChoice> choices = List.of(new ChatChoice(0,
                    new ChatMessage(Role.ASSISTANT, content, null, null, null),
                    root.path("done").asBoolean(false) ? "stop" : null));
            Usage usage = new Usage(root.path("prompt_eval_count").asInt(0), root.path("eval_count").asInt(0), 0);
            return new ChatResponse(null, root.path("model").asText(null), 0L, choices, usage);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析 ollama 响应失败", e);
        }
    }

    private EmbeddingResult parseEmbed(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            List<Embedding> embeddings = new ArrayList<>();
            for (JsonNode vec : root.path("embeddings")) {
                float[] arr = new float[vec.size()];
                for (int i = 0; i < vec.size(); i++) {
                    arr[i] = (float) vec.get(i).asDouble();
                }
                embeddings.add(new Embedding(embeddings.size(), arr));
            }
            return new EmbeddingResult(null, embeddings, null);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.PARSE, "解析 ollama 向量响应失败", e);
        }
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new AiException(PROVIDER_ID, FailureKind.CLIENT, "序列化请求失败", e);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String trim(String url) {
        return url == null ? "" : url.replaceAll("/+$", "");
    }
}
