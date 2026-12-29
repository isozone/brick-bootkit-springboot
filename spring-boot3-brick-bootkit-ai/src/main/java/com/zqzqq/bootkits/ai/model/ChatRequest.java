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
import java.util.Map;

/**
 * 一次对话请求。字段为 null 时由 provider 兜底默认值。
 *
 * @param providerId     指定 provider（可选；为空按链路由，指定则单次定向、不降级）
 * @param model          模型名
 * @param messages       消息列表
 * @param temperature    采样温度
 * @param maxTokens      最大生成 token
 * @param topP           核采样
 * @param stop           停止序列
 * @param user           终端用户标识（可选）
 * @param tools          可用工具定义（tool-use）
 * @param responseFormat 结构化输出（response_format）
 * @param timeout        本次请求超时覆盖（可选）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ChatRequest(String providerId, String model, List<ChatMessage> messages, Double temperature,
                          Integer maxTokens, Double topP, List<String> stop, String user, List<ToolSpec> tools,
                          Object responseFormat, Duration timeout) {

    public ChatRequest {
        messages = messages == null ? List.of() : List.copyOf(messages);
        stop = stop == null ? null : List.copyOf(stop);
        tools = tools == null ? null : List.copyOf(tools);
    }

    /** 兼容 9 参构造。 */
    public ChatRequest(String providerId, String model, List<ChatMessage> messages, Double temperature,
                       Integer maxTokens, Double topP, List<String> stop, String user, List<ToolSpec> tools) {
        this(providerId, model, messages, temperature, maxTokens, topP, stop, user, tools, null, null);
    }

    /** 兼容 10 参构造。 */
    public ChatRequest(String providerId, String model, List<ChatMessage> messages, Double temperature,
                       Integer maxTokens, Double topP, List<String> stop, String user, List<ToolSpec> tools,
                       Object responseFormat) {
        this(providerId, model, messages, temperature, maxTokens, topP, stop, user, tools, responseFormat, null);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** ChatRequest 构造器。 */
    public static final class Builder {

        private String providerId;
        private String model;
        private final List<ChatMessage> messages = new ArrayList<>();
        private Double temperature;
        private Integer maxTokens;
        private Double topP;
        private List<String> stop;
        private String user;
        private List<ToolSpec> tools;
        private Object responseFormat;
        private Duration timeout;

        public Builder providerId(String p) {
            this.providerId = p;
            return this;
        }

        public Builder model(String m) {
            this.model = m;
            return this;
        }

        public Builder message(ChatMessage m) {
            this.messages.add(m);
            return this;
        }

        public Builder messages(List<ChatMessage> ms) {
            this.messages.addAll(ms);
            return this;
        }

        public Builder system(String content) {
            this.messages.add(ChatMessage.system(content));
            return this;
        }

        public Builder userMessage(String content) {
            this.messages.add(ChatMessage.user(content));
            return this;
        }

        public Builder temperature(Double t) {
            this.temperature = t;
            return this;
        }

        public Builder maxTokens(Integer n) {
            this.maxTokens = n;
            return this;
        }

        public Builder topP(Double p) {
            this.topP = p;
            return this;
        }

        public Builder stop(List<String> s) {
            this.stop = s;
            return this;
        }

        public Builder endUserId(String u) {
            this.user = u;
            return this;
        }

        public Builder tools(List<ToolSpec> t) {
            this.tools = t;
            return this;
        }

        public Builder responseFormat(Object format) {
            this.responseFormat = format;
            return this;
        }

        public Builder timeout(Duration t) {
            this.timeout = t;
            return this;
        }

        public Builder jsonMode() {
            this.responseFormat = Map.of("type", "json_object");
            return this;
        }

        public Builder jsonSchema(String name, Object schema, boolean strict) {
            this.responseFormat = Map.of("type", "json_schema",
                    "json_schema", Map.of("name", name, "schema", schema, "strict", strict));
            return this;
        }

        public ChatRequest build() {
            return new ChatRequest(providerId, model, messages, temperature, maxTokens, topP, stop, user, tools,
                    responseFormat, timeout);
        }
    }
}
