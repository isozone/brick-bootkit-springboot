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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.AiProviderInfo;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.model.Usage;
import com.zqzqq.bootkits.ai.model.ToolCall;
import com.zqzqq.bootkits.ai.model.ToolSpec;
import com.zqzqq.bootkits.ai.observability.AiMetrics;
import com.zqzqq.bootkits.ai.observability.AiTracing;
import com.zqzqq.bootkits.ai.observability.CostEstimator;
import com.zqzqq.bootkits.ai.registry.ChainResolver;
import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.Capability;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * 默认门面：能力感知链 + 跨 provider 降级 + last 粘性 + 流式路由 + agent 工具循环 + 可选指标。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class DefaultAiGateway implements AiGateway {

    private static final Logger log = LoggerFactory.getLogger(DefaultAiGateway.class);

    private final ChainResolver chainResolver;
    private final ProviderRegistry registry;
    private final AiProperties props;
    private final AiMetrics metrics;
    private final ToolRegistry toolRegistry;
    private final AiTracing tracing;
    private final CostEstimator costEstimator;
    private final com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker breaker;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<Capability, AtomicInteger> lastIndex = new ConcurrentHashMap<>();

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props) {
        this(chainResolver, registry, props, null, null, null, null, null);
    }

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props, AiMetrics metrics) {
        this(chainResolver, registry, props, metrics, null, null, null, null);
    }

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props,
                            AiMetrics metrics, ToolRegistry toolRegistry) {
        this(chainResolver, registry, props, metrics, toolRegistry, null, null, null);
    }

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props,
                            AiMetrics metrics, ToolRegistry toolRegistry, AiTracing tracing) {
        this(chainResolver, registry, props, metrics, toolRegistry, tracing, null, null);
    }

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props,
                            AiMetrics metrics, ToolRegistry toolRegistry, AiTracing tracing, CostEstimator costEstimator) {
        this(chainResolver, registry, props, metrics, toolRegistry, tracing, costEstimator, null);
    }

    public DefaultAiGateway(ChainResolver chainResolver, ProviderRegistry registry, AiProperties props,
                            AiMetrics metrics, ToolRegistry toolRegistry, AiTracing tracing, CostEstimator costEstimator,
                            com.zqzqq.bootkits.ai.resilience.ProviderCircuitBreaker breaker) {
        this.chainResolver = chainResolver;
        this.registry = registry;
        this.props = props;
        this.metrics = metrics;
        this.toolRegistry = toolRegistry;
        this.tracing = tracing;
        this.costEstimator = costEstimator;
        this.breaker = breaker;
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            throw new AiException("-", FailureKind.CLIENT, "request 不能为空");
        }
        if (tracing != null) {
            return tracing.observe("CHAT", () -> runWithFailover(Capability.CHAT, props.getChatChain(),
                    request.providerId(), provider -> ((ChatModel) provider).chat(request)));
        }
        return runWithFailover(Capability.CHAT, props.getChatChain(), request.providerId(),
                provider -> ((ChatModel) provider).chat(request));
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        if (request == null) {
            throw new AiException("-", FailureKind.CLIENT, "request 不能为空");
        }
        if (tracing != null) {
            return tracing.observe("EMBEDDING", () -> runWithFailover(Capability.EMBEDDING, props.getEmbeddingChain(),
                    request.providerId(), provider -> new com.zqzqq.bootkits.ai.provider.batching.BatchingEmbeddingModel(
                            (EmbeddingModel) provider).embed(request)));
        }
        return runWithFailover(Capability.EMBEDDING, props.getEmbeddingChain(), request.providerId(),
                provider -> new com.zqzqq.bootkits.ai.provider.batching.BatchingEmbeddingModel(
                        (EmbeddingModel) provider).embed(request));
    }

    @Override
    public <T> T chatStructured(ChatRequest request, Class<T> type) {
        if (request == null || type == null) {
            throw new AiException("-", FailureKind.CLIENT, "request/type 不能为空");
        }
        ChatRequest jsonReq = ChatRequest.builder()
                .providerId(request.providerId())
                .model(request.model())
                .messages(request.messages())
                .temperature(request.temperature())
                .maxTokens(request.maxTokens())
                .topP(request.topP())
                .stop(request.stop())
                .endUserId(request.user())
                .tools(request.tools())
                .jsonMode()
                .timeout(request.timeout())
                .build();
        ChatResponse response = chat(jsonReq);
        String content = response.content();
        if (content == null || content.isBlank()) {
            throw new AiException("-", FailureKind.PARSE, "结构化输出为空");
        }
        try {
            return mapper.readValue(content, type);
        } catch (JsonProcessingException e) {
            throw new AiException("-", FailureKind.PARSE, "结构化输出解析失败", e);
        }
    }

    @Override
    public void chatStream(ChatRequest request, ChatStreamHandler handler) {
        if (request == null || handler == null) {
            throw new AiException("-", FailureKind.CLIENT, "request/handler 不能为空");
        }
        List<AiProvider> chain = (request.providerId() != null)
                ? List.of(pinned(Capability.STREAMING, request.providerId()))
                : chainResolver.order(Capability.STREAMING, props.getChatChain()).stream()
                        .filter(p -> p instanceof StreamingChatModel).toList();
        if (chain.isEmpty()) {
            throw new AiException("-", FailureKind.CLIENT, "无支持 STREAMING 的 provider");
        }
        AiProvider provider = chain.get(0);
        long t0 = System.currentTimeMillis();
        try {
            ((StreamingChatModel) provider).stream(request, handler);
            if (metrics != null) {
                metrics.record("STREAMING", provider.providerId(), "ok", System.currentTimeMillis() - t0);
            }
        } catch (AiException e) {
            if (metrics != null) {
                metrics.record("STREAMING", provider.providerId(), e.getKind().name(), System.currentTimeMillis() - t0);
            }
            throw e;
        }
    }

    @Override
    public ChatResponse chatWithTools(ChatRequest request, int maxSteps) {
        if (request == null) {
            throw new AiException("-", FailureKind.CLIENT, "request 不能为空");
        }
        if (toolRegistry == null || toolRegistry.size() == 0) {
            return chat(request);
        }
        List<ChatMessage> messages = new ArrayList<>(request.messages());
        List<ToolSpec> tools = toolRegistry.toToolSpecs();
        ChatResponse response = null;
        for (int step = 0; step < Math.max(1, maxSteps); step++) {
            ChatRequest stepRequest = new ChatRequest(request.providerId(), request.model(), messages,
                    request.temperature(), request.maxTokens(), request.topP(), request.stop(), request.user(), tools,
                    request.responseFormat(), request.timeout());
            response = chat(stepRequest);
            ChatMessage assistant = response.choices().isEmpty() ? null : response.choices().get(0).message();
            if (assistant == null || assistant.toolCalls() == null || assistant.toolCalls().isEmpty()) {
                return response;
            }
            messages.add(assistant);
            for (ToolCall call : assistant.toolCalls()) {
                messages.add(ChatMessage.tool(call.id(), executeTool(call)));
            }
        }
        return response;
    }

    private String executeTool(ToolCall call) {
        ToolCallback callback = toolRegistry == null ? null : toolRegistry.byName(call.name()).orElse(null);
        if (callback == null) {
            return "{\"error\":\"unknown tool " + call.name() + "\"}";
        }
        try {
            Map<String, Object> args = (call.arguments() == null || call.arguments().isBlank())
                    ? Map.of() : mapper.readValue(call.arguments(), new TypeReference<Map<String, Object>>() { });
            Object result = callback.call(args);
            return (result instanceof String s) ? s : mapper.writeValueAsString(result);
        } catch (Exception e) {
            log.warn("工具执行失败: {}", e.getMessage());
            return "{\"error\":\"" + safe(e.getMessage()) + "\"}";
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s.replace('"', '\'');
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
            if (breaker != null && size > 1 && breaker.isOpen(provider.providerId())) {
                log.debug("跳过熔断中的 provider: {}", provider.providerId());
                continue;
            }
            long t0 = System.nanoTime();
            try {
                R result = call.apply(provider);
                if (breaker != null) {
                    breaker.recordSuccess(provider.providerId());
                }
                lastIndex.computeIfAbsent(capability, k -> new AtomicInteger(0)).set(idx);
                record(capability, provider, "ok", t0);
                recordUsage(provider, result);
                return result;
            } catch (AiException e) {
                record(capability, provider, e.getKind().name(), t0);
                if (breaker != null && e.getKind().failoverable()) {
                    breaker.recordFailure(provider.providerId());
                }
                boolean lastCandidate = (off == size - 1);
                if (!e.getKind().failoverable() || lastCandidate) {
                    throw e;
                }
                if (metrics != null) {
                    metrics.recordFailover(capability.name());
                }
                log.warn("AI provider '{}' 调用失败(kind={})，降级到下一个: {}",
                        provider.providerId(), e.getKind(), e.getMessage());
            }
        }
        throw new AiException("-", FailureKind.RETRYABLE, "所有 provider 均失败或处于熔断: " + capability);
    }

    private void record(Capability capability, AiProvider provider, String outcome, long startNano) {
        if (metrics != null) {
            metrics.record(capability.name(), provider.providerId(), outcome, (System.nanoTime() - startNano) / 1_000_000L);
        }
    }

    private void recordUsage(AiProvider provider, Object result) {
        if (!(result instanceof ChatResponse response) || response.usage() == null) {
            return;
        }
        Usage usage = response.usage();
        if (metrics != null) {
            metrics.recordUsage(provider.providerId(), response.model(),
                    usage.promptTokens(), usage.completionTokens(), usage.totalTokens());
            if (costEstimator != null) {
                java.math.BigDecimal cost = costEstimator.estimateUsd(response.model(), usage);
                if (cost != null) {
                    metrics.recordCost(provider.providerId(), response.model(), cost.doubleValue());
                }
            }
        }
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
