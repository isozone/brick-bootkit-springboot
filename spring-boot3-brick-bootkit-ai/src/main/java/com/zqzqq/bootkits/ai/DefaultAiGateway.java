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

package com.zqzqq.bootkits.ai;

import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.model.AiProviderInfo;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.spi.AiChatProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 默认门面：按 {@code plugin.ai.provider} 选择 provider，缺失时降级到 fallback，
 * 并对 model/temperature/maxTokens 做全局默认兜底。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class DefaultAiGateway implements AiGateway {

    private static final Logger log = LoggerFactory.getLogger(DefaultAiGateway.class);

    private final Map<String, AiChatProvider> providers;
    private final AiProperties props;

    public DefaultAiGateway(List<AiChatProvider> providers, AiProperties props) {
        this.props = props;
        this.providers = new LinkedHashMap<>();
        if (providers != null) {
            for (AiChatProvider provider : providers) {
                this.providers.put(provider.providerId(), provider);
            }
        }
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            throw new AiException(props.getProvider(), "request 不能为空");
        }
        return resolve().chat(withDefaults(request));
    }

    @Override
    public AiProviderInfo current() {
        AiChatProvider provider = resolve();
        return new AiProviderInfo(provider.providerId(), props.getModel());
    }

    private AiChatProvider resolve() {
        String id = props.getProvider();
        AiChatProvider provider = providers.get(id);
        if (provider == null && isNotBlank(props.getFallbackProvider())) {
            provider = providers.get(props.getFallbackProvider());
            if (provider != null) {
                log.warn("AI provider '{}' 不可用，降级到 '{}'", id, props.getFallbackProvider());
            }
        }
        if (provider == null) {
            throw new AiException(id, "未找到可用的 AI provider: " + id + "（已注册: " + providers.keySet() + "）");
        }
        return provider;
    }

    private ChatRequest withDefaults(ChatRequest r) {
        String model = isNotBlank(r.model()) ? r.model() : props.getModel();
        Double temperature = r.temperature() != null ? r.temperature() : props.getTemperature();
        Integer maxTokens = r.maxTokens() != null ? r.maxTokens() : props.getMaxTokens();
        return new ChatRequest(model, r.messages(), temperature, maxTokens, r.topP(), r.stop(), r.user());
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }
}
