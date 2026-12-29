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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 录制向量调用到 JSONL（type=embed）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class RecordingEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final Path file;
    private final ObjectMapper mapper;
    private final ReplayCodec codec;

    public RecordingEmbeddingModel(EmbeddingModel delegate, Path file) {
        this(delegate, file, new ObjectMapper());
    }

    RecordingEmbeddingModel(EmbeddingModel delegate, Path file, ObjectMapper mapper) {
        this.delegate = delegate;
        this.file = file;
        this.mapper = mapper;
        this.codec = new ReplayCodec(mapper);
    }

    @Override
    public String providerId() {
        return "recording:" + delegate.providerId();
    }

    @Override
    public String defaultModel() {
        return delegate.defaultModel();
    }

    @Override
    public String defaultEmbeddingModel() {
        return delegate.defaultEmbeddingModel();
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        EmbeddingResult result = delegate.embed(request);
        try {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", "embed");
            entry.put("key", codec.key(request));
            entry.put("response", mapper.writeValueAsString(result));
            Files.writeString(file, mapper.writeValueAsString(entry) + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // 录制失败不影响主调用
        }
        return result;
    }
}
