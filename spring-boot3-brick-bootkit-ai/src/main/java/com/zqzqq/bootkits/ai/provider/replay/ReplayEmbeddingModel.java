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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 回放向量录制（type=embed）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ReplayEmbeddingModel implements EmbeddingModel {

    private final Map<String, String> responses;
    private final ObjectMapper mapper;
    private final ReplayCodec codec;

    public ReplayEmbeddingModel(Path file) {
        this(file, new ObjectMapper());
    }

    ReplayEmbeddingModel(Path file, ObjectMapper mapper) {
        this.mapper = mapper;
        this.codec = new ReplayCodec(mapper);
        this.responses = load(file, mapper);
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
                if ("embed".equals(node.path("type").asText())) {
                    map.put(node.path("key").asText(), node.path("response").asText());
                }
            }
        } catch (IOException e) {
            throw new AiException("replay", FailureKind.PARSE, "读取向量录制失败", e);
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
    public String defaultEmbeddingModel() {
        return "replay";
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        String recorded = responses.get(codec.key(request));
        if (recorded == null) {
            throw new AiException("replay", FailureKind.CLIENT, "无匹配的向量录制");
        }
        try {
            return mapper.readValue(recorded, EmbeddingResult.class);
        } catch (IOException e) {
            throw new AiException("replay", FailureKind.PARSE, "反序列化向量录制失败", e);
        }
    }
}
