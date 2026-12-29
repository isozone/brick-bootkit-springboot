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

package com.zqzqq.bootkits.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code plugin.ai.*} 配置。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@ConfigurationProperties(prefix = "plugin.ai")
public class AiProperties {

    /** 是否启用 AI 能力总开关。 */
    private boolean enabled = true;

    /** 选用的 provider 标识。 */
    private String provider = "openai-compat";

    /** 默认模型，请求未显式指定时使用。 */
    private String model = "gpt-4o-mini";

    /** 全局默认温度，请求未指定时使用；null 表示不下发。 */
    private Double temperature;

    /** 全局默认最大 token，请求未指定时使用；null 表示不下发。 */
    private Integer maxTokens;

    /** 单次 HTTP 请求超时。 */
    private Duration timeout = Duration.ofSeconds(30);

    /** 可重试错误（429/5xx/网络异常）的最大重试次数（不含首次）。 */
    private int maxRetries = 2;

    /** 主 provider 不可用时的降级 provider；空表示不降级。 */
    private String fallbackProvider;

    /** OpenAI 兼容 provider 配置。 */
    private OpenAiCompat openai = new OpenAiCompat();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public String getFallbackProvider() {
        return fallbackProvider;
    }

    public void setFallbackProvider(String fallbackProvider) {
        this.fallbackProvider = fallbackProvider;
    }

    public OpenAiCompat getOpenai() {
        return openai;
    }

    public void setOpenai(OpenAiCompat openai) {
        this.openai = openai;
    }

    /**
     * OpenAI 兼容 provider 的配置。
     */
    public static class OpenAiCompat {

        /** 是否装配 OpenAI 兼容 provider。 */
        private boolean enabled = true;

        /** 形如 https://api.openai.com/v1 的基础地址。 */
        private String baseUrl = "https://api.openai.com/v1";

        /** API Key，建议由环境变量/外部密钥注入，不入库、不打日志。 */
        private String apiKey;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }
    }
}
