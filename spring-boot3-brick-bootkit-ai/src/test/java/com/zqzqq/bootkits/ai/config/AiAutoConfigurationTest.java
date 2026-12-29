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
import com.zqzqq.bootkits.ai.mcp.McpToolServer;
import com.zqzqq.bootkits.ai.provider.ollama.OllamaProvider;
import com.zqzqq.bootkits.ai.provider.openai.OpenAiCompatibleProvider;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class AiAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiAutoConfiguration.class));

    @Test
    void enabledByDefaultWiresOpenaiOnly() {
        runner.withPropertyValues("plugin.ai.openai.api-key=sk-x").run(ctx -> {
            assertThat(ctx).hasSingleBean(AiGateway.class);
            assertThat(ctx).hasSingleBean(OpenAiCompatibleProvider.class);
            assertThat(ctx).doesNotHaveBean(OllamaProvider.class);
            assertThat(ctx).hasSingleBean(HttpJsonClient.class);
            assertThat(ctx).hasSingleBean(ProviderRegistry.class);
            assertThat(ctx).hasSingleBean(ChainResolver.class);
            assertThat(ctx).hasSingleBean(ToolRegistry.class);
            assertThat(ctx).hasSingleBean(McpToolServer.class);
            assertThat(ctx.getBean(ProviderRegistry.class).size()).isEqualTo(1);
        });
    }

    @Test
    void ollamaEnabledRegistersSecondProvider() {
        runner.withPropertyValues("plugin.ai.openai.api-key=sk-x", "plugin.ai.ollama.enabled=true").run(ctx -> {
            assertThat(ctx).hasSingleBean(OllamaProvider.class);
            assertThat(ctx.getBean(ProviderRegistry.class).size()).isEqualTo(2);
        });
    }

    @Test
    void disabledWiresNothing() {
        runner.withPropertyValues("plugin.ai.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AiGateway.class));
    }

    @Test
    void openaiDisabledRemovesProviderButKeepsGateway() {
        runner.withPropertyValues("plugin.ai.openai.enabled=false").run(ctx -> {
            assertThat(ctx).hasSingleBean(AiGateway.class);
            assertThat(ctx).doesNotHaveBean(OpenAiCompatibleProvider.class);
            assertThat(ctx.getBean(ProviderRegistry.class).size()).isZero();
        });
    }
}
