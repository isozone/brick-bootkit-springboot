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
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.AiProviderInfo;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.Capability;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * 默认门面（M2）：能力感知链 + 跨 provider 降级 + `last` 粘性起始点。
 * 传输层重试在 provider/HttpJsonClient 内，这里只处理“换 provider”。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class DefaultAiGateway implements AiGateway {

    private static final Logger log = LoggerFactory.getLogger(DefaultAiGateway.class);

    private final ChainResolver chainResolver;
    private final ProviderRegistry registry;
    private final AiProperties props;
    private final Map<Capability, AtomicInteger> lastIndex = new ConcurrentHashMap<>();

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props) {
        this.chainResolver = chainResolver;
        this.registry = registry;
        this.props = props;
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            throw new AiException("-", FailureKind.CLIENT, "request 不能为空");
        }
        return runWithFailover(Capability.CHAT, props.getChatChain(), request.providerId(),
                provider -> ((ChatModel) provider).chat(request));
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        if (request == null) {
            throw new AiException("-", FailureKind.CLIENT, "request 不能为空");
        }
        return runWithFailover(Capability.EMBEDDING, props.getEmbeddingChain(), request.providerId(),
                provider -> ((EmbeddingModel) provider).embed(request));
    }

    @Override
    public AiProviderInfo chatProvider() {
        return describe(Capability.CHAT, props.getChatChain());
    }

    @Override
    public AiProviderInfo embeddingProvider() {
        return describe(Capability.EMBEDDING, props.getEmbeddingChain());
    }

    private AiProviderInfo describe(Capability capability, List<String> chain) {
        AiProvider provider = chainResolver.order(capability, chain).stream().findFirst().orElse(null);
        if (provider == null) {
            return new AiProviderInfo("-", null);
        }
        String model = (capability == Capability.EMBEDDING && provider instanceof EmbeddingModel em)
                ? em.defaultEmbeddingModel() : provider.defaultModel();
        return new AiProviderInfo(provider.providerId(), model);
    }

    private <R> R runWithFailover(Capability capability, List<String> chainConfig, String pinId,
                                  Function<AiProvider, R> call) {
        List<AiProvider> chain = (pinId != null)
                ? List.of(pinned(capability, pinId))
                : chainResolver.order(capability, chainConfig);
        if (chain.isEmpty()) {
            throw new AiException(pinId != null ? pinId : "-", FailureKind.CLIENT, "无支持 " + capability + " 的 provider");
        }
        int size = chain.size();
        int start = (size <= 1 || props.getFailover().getStrategy() == AiProperties.FailoverStrategy.FIRST)
                ? 0
                : lastIndex.getOrDefault(capability, new AtomicInteger(0)).get();

        for (int off = 0; off < size; off++) {
            int idx = (start + off) % size;
            AiProvider provider = chain.get(idx);
            try {
                R result = call.apply(provider);
                lastIndex.computeIfAbsent(capability, k -> new AtomicInteger(0)).set(idx);
                return result;
            } catch (AiException e) {
                boolean lastCandidate = (off == size - 1);
                if (!e.getKind().failoverable() || lastCandidate) {
                    throw e;
                }
                log.warn("AI provider '{}' 调用失败(kind={})，降级到下一个: {}",
                        provider.providerId(), e.getKind(), e.getMessage());
            }
        }
        throw new AiException("-", FailureKind.CLIENT, "所有 provider 均失败: " + capability);
    }

    private AiProvider pinned(Capability capability, String pinId) {
        AiProvider provider = registry.byId(pinId)
                .orElseThrow(() -> new AiException(pinId, FailureKind.CLIENT, "未注册的 provider"));
        if (!provider.supports(capability)) {
            throw new AiException(pinId, FailureKind.CLIENT, "provider 不支持 " + capability);
        }
        return provider;
    }
}
