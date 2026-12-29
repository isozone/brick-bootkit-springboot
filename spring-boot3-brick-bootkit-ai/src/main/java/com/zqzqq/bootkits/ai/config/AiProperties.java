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
import java.util.ArrayList;
import java.util.List;

/**
 * {@code plugin.ai.*} 配置（M2）：能力链 + 两层韧性 + 各 provider 参数。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@ConfigurationProperties(prefix = "plugin.ai")
public class AiProperties {

    /** AI 能力总开关。 */
    private boolean enabled = true;

    /** 对话 provider 链（按优先级）；空=自动发现所有支持 CHAT 的 provider。 */
    private List<String> chatChain = new ArrayList<>();

    /** 向量 provider 链；空=自动发现所有支持 EMBEDDING 的 provider。 */
    private List<String> embeddingChain = new ArrayList<>();

    /** 跨 provider 降级策略。 */
    private Failover failover = new Failover();

    /** 传输层超时/重试。 */
    private Transport transport = new Transport();

    /** OpenAI 兼容 provider 配置。 */
    private OpenAiCompat openai = new OpenAiCompat();

    /** Ollama provider 配置（默认关闭）。 */
    private OllamaCompat ollama = new OllamaCompat();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getChatChain() {
        return chatChain;
    }

    public void setChatChain(List<String> chatChain) {
        this.chatChain = chatChain;
    }

    public List<String> getEmbeddingChain() {
        return embeddingChain;
    }

    public void setEmbeddingChain(List<String> embeddingChain) {
        this.embeddingChain = embeddingChain;
    }

    public Failover getFailover() {
        return failover;
    }

    public void setFailover(Failover failover) {
        this.failover = failover;
    }

    public Transport getTransport() {
        return transport;
    }

    public void setTransport(Transport transport) {
        this.transport = transport;
    }

    public OpenAiCompat getOpenai() {
        return openai;
    }

    public void setOpenai(OpenAiCompat openai) {
        this.openai = openai;
    }

    public OllamaCompat getOllama() {
        return ollama;
    }

    public void setOllama(OllamaCompat ollama) {
        this.ollama = ollama;
    }

    /** 降级策略。 */
    public enum FailoverStrategy {
        /** 固定优先链首。 */
        FIRST,
        /** 粘性：优先用上次成功的 provider（默认）。 */
        LAST
    }

    /**
     * 跨 provider 降级配置。
     */
    public static class Failover {
        private FailoverStrategy strategy = FailoverStrategy.LAST;

        public FailoverStrategy getStrategy() {
            return strategy;
        }

        public void setStrategy(FailoverStrategy strategy) {
            this.strategy = strategy;
        }
    }

    /**
     * 传输层配置。
     */
    public static class Transport {
        private Duration timeout = Duration.ofSeconds(30);
        private int maxRetries = 2;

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
    }

    /**
     * OpenAI 兼容 provider 配置（对话 + 向量）。
     */
    public static class OpenAiCompat {

        /** 是否装配 OpenAI 兼容 provider。 */
        private boolean enabled = true;

        /** 形如 https://api.openai.com/v1 的基础地址（任何 OpenAI 兼容网关均可）。 */
        private String baseUrl = "https://api.openai.com/v1";

        /** API Key，建议由环境变量/外部密钥注入，不入库、不打日志。 */
        private String apiKey;

        /** 默认对话模型。 */
        private String model = "gpt-4o-mini";

        /** 默认向量模型。 */
        private String embeddingModel = "text-embedding-3-small";

        /** 向量维度（写入请求 dimensions 并用于向量库一致性校验）；null 表示不下发。 */
        private Integer embeddingDimension = 1536;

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

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getEmbeddingModel() {
            return embeddingModel;
        }

        public void setEmbeddingModel(String embeddingModel) {
            this.embeddingModel = embeddingModel;
        }

        public Integer getEmbeddingDimension() {
            return embeddingDimension;
        }

        public void setEmbeddingDimension(Integer embeddingDimension) {
            this.embeddingDimension = embeddingDimension;
        }
    }

    /**
     * Ollama provider 配置。
     */
    public static class OllamaCompat {

        /** 是否装配 ollama provider（默认关闭，按需开启）。 */
        private boolean enabled = false;

        private String baseUrl = "http://localhost:11434";
        private String model = "qwen2.5";
        private String embeddingModel = "nomic-embed-text";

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

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getEmbeddingModel() {
            return embeddingModel;
        }

        public void setEmbeddingModel(String embeddingModel) {
            this.embeddingModel = embeddingModel;
        }
    }
}
