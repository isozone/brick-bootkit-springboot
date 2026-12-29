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

package com.zqzqq.bootkits.springboot.starter.ai;

import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.core.communication.PluginServiceRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * AI 工具桥接自动配置：仅当 classpath 同时存在 AI 模块（{@link ToolCallback}）与
 * {@link PluginServiceRegistry} 时，注册把能力注册表暴露为工具的 {@link CapabilityToolContributor}。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnClass(ToolCallback.class)
@ConditionalOnBean(PluginServiceRegistry.class)
public class AiToolBridgeAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public CapabilityToolContributor capabilityToolContributor(PluginServiceRegistry registry) {
        return new CapabilityToolContributor(registry);
    }
}
