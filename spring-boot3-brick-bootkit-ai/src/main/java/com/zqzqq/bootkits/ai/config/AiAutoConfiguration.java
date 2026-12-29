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
import com.zqzqq.bootkits.ai.provider.openai.OpenAiCompatibleProvider;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;

/**
 * AI 能力自动配置（M2）：装配共享传输、OpenAI provider、注册表、链解析与门面。
 * 通过 {@code plugin.ai.enabled=false} 关闭；自定义 provider bean 会自动进入注册表。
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
    public AiGateway aiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props) {
        return new DefaultAiGateway(chainResolver, registry, props);
    }
}
