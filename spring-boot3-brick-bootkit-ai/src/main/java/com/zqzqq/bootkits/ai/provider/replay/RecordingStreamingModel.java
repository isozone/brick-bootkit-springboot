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
import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 录制流式对话：透传 chunk 给调用方的同时收集，结束时写入 JSONL（type=stream）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class RecordingStreamingModel implements StreamingChatModel {

    private final StreamingChatModel delegate;
    private final Path file;
    private final ObjectMapper mapper;
    private final ReplayCodec codec;

    public RecordingStreamingModel(StreamingChatModel delegate, Path file) {
        this(delegate, file, new ObjectMapper());
    }

    RecordingStreamingModel(StreamingChatModel delegate, Path file, ObjectMapper mapper) {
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
        return delegate.chat(request);
    }

    @Override
    public void stream(ChatRequest request, ChatStreamHandler handler) {
        List<ChatChunk> collected = new ArrayList<>();
        delegate.stream(request, new ChatStreamHandler() {
            @Override
            public void onChunk(ChatChunk chunk) {
                collected.add(chunk);
                handler.onChunk(chunk);
            }

            @Override
            public void onComplete() {
                persist(request, collected);
                handler.onComplete();
            }

            @Override
            public void onError(Throwable error) {
                handler.onError(error);
            }
        });
    }

    private void persist(ChatRequest request, List<ChatChunk> chunks) {
        try {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", "stream");
            entry.put("key", codec.key(request));
            entry.put("chunks", mapper.writeValueAsString(chunks));
            Files.writeString(file, mapper.writeValueAsString(entry) + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // 录制失败不影响主调用
        }
    }
}
