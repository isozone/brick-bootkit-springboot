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

import com.zqzqq.bootkits.ai.AiGateway;
import com.zqzqq.bootkits.ai.DefaultAiGateway;
import com.zqzqq.bootkits.ai.mcp.McpToolServer;
import com.zqzqq.bootkits.ai.observability.AiMetrics;
import com.zqzqq.bootkits.ai.provider.ollama.OllamaProvider;
import com.zqzqq.bootkits.ai.provider.openai.OpenAiCompatibleProvider;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.spi.ToolContributor;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;

/**
 * AI 能力主自动配置：装配共享传输、provider（OpenAI 常开、Ollama 按需）、注册表、链解析、
 * 工具注册表与 MCP 网关、门面。指标/健康见 observability 包内的独立自动配置。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "plugin.ai", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AiProperties.class)
public class AiAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public HttpJsonClient aiHttpJsonClient(AiProperties props) {
        AiProperties.Transport t = props.getTransport();
        return new HttpJsonClient(t.getTimeout(), t.getMaxRetries());
    }

    @Bean
    @ConditionalOnProperty(prefix = "plugin.ai.openai", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(OpenAiCompatibleProvider.class)
    public OpenAiCompatibleProvider openAiCompatibleProvider(AiProperties props, HttpJsonClient httpJsonClient) {
        return new OpenAiCompatibleProvider(props.getOpenai(), httpJsonClient);
    }

    @Bean
    @ConditionalOnProperty(prefix = "plugin.ai.ollama", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(OllamaProvider.class)
    public OllamaProvider ollamaProvider(AiProperties props, HttpJsonClient httpJsonClient) {
        return new OllamaProvider(props.getOllama(), httpJsonClient);
    }

    @Bean
    @ConditionalOnMissingBean
    public ProviderRegistry aiProviderRegistry(List<AiProvider> providers) {
        return new ProviderRegistry(providers);
    }

    @Bean
    @ConditionalOnMissingBean
    public ChainResolver aiChainResolver(ProviderRegistry registry) {
        return new ChainResolver(registry);
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolRegistry aiToolRegistry(List<ToolCallback> callbacks, List<ToolContributor> contributors) {
        return new ToolRegistry(callbacks, contributors);
    }

    @Bean
    @ConditionalOnMissingBean
    public McpToolServer aiMcpToolServer(ToolRegistry toolRegistry,
                                         ObjectProvider<com.zqzqq.bootkits.ai.mcp.ToolGuard> guardProvider) {
        return new McpToolServer(toolRegistry, guardProvider.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.mcp.McpResourceProvider aiMcpResourceProvider() {
        return com.zqzqq.bootkits.ai.mcp.McpResourceProvider.empty();
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.mcp.McpJsonRpcHandler aiMcpJsonRpcHandler(
            McpToolServer server, com.zqzqq.bootkits.ai.mcp.McpResourceProvider resources) {
        return new com.zqzqq.bootkits.ai.mcp.McpJsonRpcHandler(server, resources, 50);
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.mcp.McpSessionRegistry aiMcpSessionRegistry() {
        return new com.zqzqq.bootkits.ai.mcp.McpSessionRegistry();
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.mcp.McpNotifier aiMcpNotifier(
            com.zqzqq.bootkits.ai.mcp.McpJsonRpcHandler handler,
            com.zqzqq.bootkits.ai.mcp.McpSessionRegistry registry) {
        return new com.zqzqq.bootkits.ai.mcp.McpNotifier(handler, registry);
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.observability.CostEstimator aiCostEstimator() {
        return new com.zqzqq.bootkits.ai.observability.DefaultCostEstimator();
    }

    @Bean
    @ConditionalOnMissingBean
    public com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker aiProviderCircuitBreaker() {
        return new com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker();
    }

    @Bean
    @ConditionalOnMissingBean
    public AiGateway aiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props,
                               ObjectProvider<AiMetrics> metricsProvider, ToolRegistry toolRegistry,
                               ObjectProvider<com.zqzqq.bootkits.ai.observability.AiTracing> tracingProvider,
                               ObjectProvider<com.zqzqq.bootkits.ai.observability.CostEstimator> costProvider,
                               ObjectProvider<com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker> breakerProvider) {
        return new DefaultAiGateway(chainResolver, registry, props, metricsProvider.getIfAvailable(),
                toolRegistry, tracingProvider.getIfAvailable(), costProvider.getIfAvailable(),
                breakerProvider.getIfAvailable());
    }
}
