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

package com.zqzqq.bootkits.ai.provider.replay;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 回放流式对话（type=stream），按请求键重放录制的 chunk 序列。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ReplayStreamingModel implements StreamingChatModel {

    private final Map<String, String> streams;
    private final ObjectMapper mapper;
    private final ReplayCodec codec;

    public ReplayStreamingModel(Path file) {
        this(file, new ObjectMapper());
    }

    ReplayStreamingModel(Path file, ObjectMapper mapper) {
        this.mapper = mapper;
        this.codec = new ReplayCodec(mapper);
        this.streams = load(file, mapper);
    }

    private static Map<String, String> load(Path file, ObjectMapper mapper) {
        Map<String, String> map = new HashMap<>();
        if (!Files.exists(file)) {
            return map;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                JsonNode node = mapper.readTree(line);
                if ("stream".equals(node.path("type").asText())) {
                    map.put(node.path("key").asText(), node.path("chunks").asText());
                }
            }
        } catch (IOException e) {
            throw new AiException("replay", FailureKind.PARSE, "读取流式录制失败", e);
        }
        return map;
    }

    @Override
    public String providerId() {
        return "replay";
    }

    @Override
    public String defaultModel() {
        return "replay";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        throw new AiException("replay", FailureKind.CLIENT, "流式回放模型不支持同步 chat()");
    }

    @Override
    public void stream(ChatRequest request, ChatStreamHandler handler) {
        String recorded = streams.get(codec.key(request));
        if (recorded == null) {
            throw new AiException("replay", FailureKind.CLIENT, "无匹配的流式录制");
        }
        try {
            List<ChatChunk> chunks = mapper.readValue(recorded, new TypeReference<List<ChatChunk>>() { });
            for (ChatChunk chunk : chunks) {
                handler.onChunk(chunk);
            }
            handler.onComplete();
        } catch (IOException e) {
            throw new AiException("replay", FailureKind.PARSE, "反序列化流式录制失败", e);
        }
    }
}
