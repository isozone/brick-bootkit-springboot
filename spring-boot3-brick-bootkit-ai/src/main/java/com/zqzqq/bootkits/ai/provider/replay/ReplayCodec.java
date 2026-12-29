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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 录制/回放的请求键与编解码工具（借鉴 CosmosBot 的 dsh-llm-replay）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ReplayCodec {

    private final ObjectMapper mapper;

    public ReplayCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** 请求规范化 JSON 的 sha256，作为录制/回放键。 */
    public String key(ChatRequest request) {
        try {
            return sha256Hex(mapper.writeValueAsString(request));
        } catch (JsonProcessingException e) {
            throw new AiException("replay", FailureKind.CLIENT, "无法规范化请求", e);
        }
    }

    /** 向量请求规范化键。 */
    public String key(EmbeddingRequest request) {
        try {
            return sha256Hex(mapper.writeValueAsString(request));
        } catch (JsonProcessingException e) {
            throw new AiException("replay", FailureKind.CLIENT, "无法规范化向量请求", e);
        }
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
