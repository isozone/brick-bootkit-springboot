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

package com.zqzqq.bootkits.ai.spi;

import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;

import java.util.Set;

/**
 * 对话能力。M2 由 {@code AiChatProvider} 更名为 {@code ChatModel}，语义更清晰并与能力对齐。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface ChatModel extends AiProvider {

    /**
     * 执行一次对话（阻塞式）。
     *
     * @param request 请求，model 为空时 provider 用自身默认模型兜底
     * @return 响应
     */
    ChatResponse chat(ChatRequest request);

    default boolean supportsStreaming() {
        return false;
    }

    @Override
    default Set<Capability> capabilities() {
        return Set.of(Capability.CHAT);
    }
}
