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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 回归测试：证明去掉 {@code @ComponentScan("com.zqzqq.bootkits")} 后，
 * 框架仍能注册默认的 {@link IntegrationConfiguration}，{@link ExtendPointConfiguration} 可正常装配。
 *
 * <p>对应 issue：去掉扫描注解后启动报
 * {@code Parameter 1 of constructor in ...ExtendPointConfiguration required a bean of type
 * ...IntegrationConfiguration that could not be found}。
 */
class SpringBootPluginStarterAutoConfigTest {

    /** 仅用自动配置，不做任何 com.zqzqq.bootkits 的组件扫描。 */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SpringBootPluginStarter.class))
            .withPropertyValues("plugin.mainPackage=com.example.demo");

    @Test
    void registersDefaultIntegrationConfigurationWithoutComponentScan() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(IntegrationConfiguration.class);
            assertThat(context.getBean(IntegrationConfiguration.class))
                    .isInstanceOf(AutoIntegrationConfiguration.class);
            // 关键：该 Bean 的构造函数需要 IntegrationConfiguration；
            // 修复前若没有组件扫描，这里会因缺少 IntegrationConfiguration 而启动失败。
            assertThat(context).hasSingleBean(ExtendPointConfiguration.class);
        });
    }

    @Test
    void yieldsToUserProvidedIntegrationConfiguration() {
        runner.withUserConfiguration(UserIntegrationConfiguration.class).run(context -> {
            assertThat(context).hasNotFailed();
            // 用户自定义存在时，默认 Bean 应正确让位，仍是单例且为用户类型。
            assertThat(context).hasSingleBean(IntegrationConfiguration.class);
            assertThat(context.getBean(IntegrationConfiguration.class))
                    .isInstanceOf(UserIntegrationConfigurationImpl.class);
        });
    }

    @Test
    void defaultBeanIsDeclaredConditionallyInAutoConfiguration() throws Exception {
        Method method = SpringBootPluginStarter.class.getMethod("autoIntegrationConfiguration");
        assertThat(method.isAnnotationPresent(Bean.class))
                .as("默认配置应通过 @Bean 在自动配置中显式声明").isTrue();
        ConditionalOnMissingBean conditional = method.getAnnotation(ConditionalOnMissingBean.class);
        assertThat(conditional)
                .as("默认配置应带 @ConditionalOnMissingBean(IntegrationConfiguration.class)").isNotNull();
        assertThat(conditional.value()).contains(IntegrationConfiguration.class);
    }

    @Test
    void autoIntegrationConfigurationIsNoLongerScanDependent() {
        boolean stillConfiguration = Arrays.stream(AutoIntegrationConfiguration.class.getAnnotations())
                .anyMatch(a -> a.annotationType().getName().equals(Configuration.class.getName()));
        assertThat(stillConfiguration)
                .as("AutoIntegrationConfiguration 不应再标注 @Configuration，避免仅靠 @ComponentScan 才注册")
                .isFalse();
    }

    @Configuration
    static class UserIntegrationConfiguration {
        @Bean
        IntegrationConfiguration integrationConfiguration() {
            return new UserIntegrationConfigurationImpl();
        }
    }

    static class UserIntegrationConfigurationImpl extends AutoIntegrationConfiguration {
        @Override
        public void checkConfig() {
            // 用户自定义实现，跳过默认校验以聚焦装配验证。
        }
    }
}
