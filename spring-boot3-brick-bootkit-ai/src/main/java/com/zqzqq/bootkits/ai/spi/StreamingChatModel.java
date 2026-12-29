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

import java.util.Set;

/**
 * 支持流式（SSE）的对话 provider。实现方声明 {@link Capability#STREAMING}。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface StreamingChatModel extends ChatModel {

    /**
     * 流式对话。回调在调用线程同步触发；实现应逐块解析并回调，结束时调用 onComplete，异常调用 onError。
     *
     * @param request 请求
     * @param handler 回调
     */
    void stream(ChatRequest request, ChatStreamHandler handler);

    @Override
    default boolean supportsStreaming() {
        return true;
    }

    @Override
    default Set<Capability> capabilities() {
        return Set.of(Capability.CHAT, Capability.STREAMING);
    }
}
