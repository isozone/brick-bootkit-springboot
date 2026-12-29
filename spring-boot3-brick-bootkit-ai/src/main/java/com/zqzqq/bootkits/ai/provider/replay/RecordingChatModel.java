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
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 录制代理：包装真实 {@link ChatModel}，把「请求键 → 响应」追加进 JSONL 文件，供 {@link ReplayModel} 回放。
 * 借鉴 dsh-llm-replay：让 provider 调用可确定复现、可做回归基线。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class RecordingChatModel implements ChatModel {

    private final ChatModel delegate;
    private final Path file;
    private final ObjectMapper mapper;
    private final ReplayCodec codec;

    public RecordingChatModel(ChatModel delegate, Path file) {
        this(delegate, file, new ObjectMapper());
    }

    RecordingChatModel(ChatModel delegate, Path file, ObjectMapper mapper) {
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
    public ChatResponse chat(ChatRequest request) {
        ChatResponse response = delegate.chat(request);
        try {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", "chat");
            entry.put("key", codec.key(request));
            entry.put("response", mapper.writeValueAsString(response));
            Files.writeString(file, mapper.writeValueAsString(entry) + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            // 录制失败不影响主调用
        }
        return response;
    }
}
