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

package com.zqzqq.bootkits.ai.observability;

import com.zqzqq.bootkits.ai.AiGateway;
import com.zqzqq.bootkits.ai.config.AiAutoConfiguration;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 健康检查自动配置：仅当 classpath 存在 Actuator 且已有 {@link AiGateway} 时注册 {@link AiHealthIndicator}。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration(after = AiAutoConfiguration.class)
@ConditionalOnClass(HealthIndicator.class)
public class AiHealthAutoConfiguration {

    @Bean(name = "aiHealthIndicator")
    @ConditionalOnBean(AiGateway.class)
    @ConditionalOnMissingBean(name = "aiHealthIndicator")
    public AiHealthIndicator aiHealthIndicator(ProviderRegistry registry) {
        return new AiHealthIndicator(registry);
    }
}
