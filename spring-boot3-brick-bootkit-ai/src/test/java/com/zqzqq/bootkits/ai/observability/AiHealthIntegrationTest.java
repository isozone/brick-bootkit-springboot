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

import com.zqzqq.bootkits.ai.config.AiAutoConfiguration;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.Capability;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AiHealthIntegrationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiAutoConfiguration.class, AiHealthAutoConfiguration.class));

    @Test
    void healthyWhenProvidersOk() {
        runner.withPropertyValues("plugin.ai.openai.api-key=sk").run(ctx -> {
            assertThat(ctx).hasBean("aiHealthIndicator");
            AiHealthIndicator indicator = ctx.getBean("aiHealthIndicator", AiHealthIndicator.class);
            assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
        });
    }

    @Test
    void downWhenAProviderUnhealthy() {
        runner.withPropertyValues("plugin.ai.openai.api-key=sk")
                .withUserConfiguration(UnhealthyProviderConfig.class)
                .run(ctx -> {
                    AiHealthIndicator indicator = ctx.getBean("aiHealthIndicator", AiHealthIndicator.class);
                    assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class UnhealthyProviderConfig {
        @Bean
        AiProvider unhealthyProvider() {
            return new AiProvider() {
                @Override
                public String providerId() {
                    return "bad";
                }

                @Override
                public String defaultModel() {
                    return "m";
                }

                @Override
                public Set<Capability> capabilities() {
                    return Set.of(Capability.CHAT);
                }

                @Override
                public boolean healthCheck() {
                    return false;
                }
            };
        }
    }
}
