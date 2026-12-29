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

package com.zqzqq.bootkits.ai.model;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 向量请求。
 *
 * @param providerId 指定 provider（可选；为空按链路由）
 * @param model      向量模型；null 时 provider 用默认向量模型
 * @param inputs     待向量化文本
 * @param user       终端用户标识（可选）
 * @param timeout    本次请求超时覆盖（可选）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record EmbeddingRequest(String providerId, String model, List<String> inputs, String user, Duration timeout) {

    public EmbeddingRequest {
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
    }

    /** 兼容 4 参构造。 */
    public EmbeddingRequest(String providerId, String model, List<String> inputs, String user) {
        this(providerId, model, inputs, user, null);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** EmbeddingRequest 构造器。 */
    public static final class Builder {
        private String providerId;
        private String model;
        private final List<String> inputs = new ArrayList<>();
        private String user;
        private Duration timeout;

        public Builder providerId(String p) {
            this.providerId = p;
            return this;
        }

        public Builder model(String m) {
            this.model = m;
            return this;
        }

        public Builder input(String text) {
            this.inputs.add(text);
            return this;
        }

        public Builder inputs(List<String> texts) {
            this.inputs.addAll(texts);
            return this;
        }

        public Builder user(String u) {
            this.user = u;
            return this;
        }

        public Builder timeout(Duration t) {
            this.timeout = t;
            return this;
        }

        public EmbeddingRequest build() {
            return new EmbeddingRequest(providerId, model, inputs, user, timeout);
        }
    }
}
