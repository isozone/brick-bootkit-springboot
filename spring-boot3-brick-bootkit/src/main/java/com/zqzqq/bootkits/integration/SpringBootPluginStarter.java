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



package com.zqzqq.bootkits.integration;

import com.zqzqq.bootkits.integration.application.AutoPluginApplication;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * spring-boot-starter
 *
 * @author starBlues
 * @version 3.0.0
 */
@ConditionalOnExpression("${" + AutoIntegrationConfiguration.ENABLE_KEY + ":true}")
@Import(AutoPluginApplication.class)
@AutoConfiguration
@EnableConfigurationProperties // 保证属性绑定后处理器存在，使 @Bean 返回的 AutoIntegrationConfiguration 绑定 plugin.*
public class SpringBootPluginStarter {

    /**
     * 注册默认的 {@link IntegrationConfiguration}（绑定 {@code plugin.*} 属性）。
     *
     * <p>此 Bean 之前在 {@code AutoIntegrationConfiguration} 上以
     * {@code @Configuration + @ConditionalOnMissingBean(IntegrationConfiguration.class)}
     * 的形式声明，导致只有对 {@code com.zqzqq.bootkits} 做 {@code @ComponentScan} 时才会被可靠注册；
     * 一旦按文档要求去掉该扫描，扩展点配置就找不到 {@code IntegrationConfiguration} 而启动失败。
     *
     * <p>改为在自动配置中显式声明 {@code @Bean @ConditionalOnMissingBean}：自动配置在用户 Bean 之后求值，
     * 因此既能保证无 {@code @ComponentScan} 时默认配置可用，又能在用户自定义
     * {@code IntegrationConfiguration} 时正确让位。
     *
     * @return 默认集成配置
     */
    @Bean
    @ConditionalOnMissingBean(IntegrationConfiguration.class)
    public AutoIntegrationConfiguration autoIntegrationConfiguration() {
        return new AutoIntegrationConfiguration();
    }
}

