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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.AiGateway;
import com.zqzqq.bootkits.ai.DefaultAiGateway;
import com.zqzqq.bootkits.ai.provider.openai.OpenAiCompatibleChatProvider;
import com.zqzqq.bootkits.ai.spi.AiChatProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;

/**
 * AI 能力自动配置：引入本模块即装配 {@link AiGateway} 与默认 provider。
 * 通过 {@code plugin.ai.enabled=false} 关闭；provider 可被自定义 bean 替换/追加。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "plugin.ai", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AiProperties.class)
public class AiAutoConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "plugin.ai.openai", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(OpenAiCompatibleChatProvider.class)
    public OpenAiCompatibleChatProvider openAiCompatibleChatProvider(AiProperties props,
                                                                     ObjectProvider<ObjectMapper> objectMapperProvider) {
        return new OpenAiCompatibleChatProvider(
                props.getOpenai(), props.getTimeout(), props.getMaxRetries(),
                objectMapperProvider.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean
    public AiGateway aiGateway(List<AiChatProvider> providers, AiProperties props) {
        return new DefaultAiGateway(providers, props);
    }
}
