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

/**
 * 统一模型调用门面（M2）：对话 + 向量，屏蔽 provider 差异，内置按能力路由与跨 provider 降级。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface AiGateway {

    /** 对话。 */
    ChatResponse chat(ChatRequest request);

    /** 向量。 */
    EmbeddingResult embed(EmbeddingRequest request);

    /** 当前对话 provider 诊断信息。 */
    AiProviderInfo chatProvider();

    /** 当前向量 provider 诊断信息。 */
    AiProviderInfo embeddingProvider();

    /** 便捷：单轮 user 文本对话。 */
    default ChatResponse chat(String userMessage) {
        return chat(ChatRequest.builder().message(ChatMessage.user(userMessage)).build());
    }

    /** 便捷：单条文本向量化。 */
    default EmbeddingResult embed(String text) {
        return embed(EmbeddingRequest.builder().input(text).build());
    }
}
