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

import com.zqzqq.bootkits.ai.model.AiProviderInfo;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;

/**
 * 统一模型调用门面（M3）：对话 + 向量 + 流式，屏蔽 provider 差异，内置按能力路由、跨 provider 降级与可观测性。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface AiGateway {

    /** 对话（阻塞式）。 */
    ChatResponse chat(ChatRequest request);

    /** 向量。 */
    EmbeddingResult embed(EmbeddingRequest request);

    /**
     * 流式对话。回调在调用线程同步触发；无支持 STREAMING 的 provider 时抛 {@code AiException}。
     */
    void chatStream(ChatRequest request, ChatStreamHandler handler);

    /** 当前对话 provider 诊断信息。 */
    AiProviderInfo chatProvider();

    /** 当前向量 provider 诊断信息。 */
    AiProviderInfo embeddingProvider();

    default ChatResponse chat(String userMessage) {
        return chat(ChatRequest.builder().message(ChatMessage.user(userMessage)).build());
    }

    default EmbeddingResult embed(String text) {
        return embed(EmbeddingRequest.builder().input(text).build());
    }
}
