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

/**
 * 可替换的对话 provider SPI。一个 provider = 一个后端（OpenAI 兼容、ollama 等），
 * 也可由插件通过 {@code @PluginService} 提供，实现动态接入新模型。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface AiChatProvider {

    /** provider 唯一标识，供 {@code plugin.ai.provider} 选择。 */
    String providerId();

    /**
     * 执行一次对话（一期为阻塞式）。
     *
     * @param request 请求，model 字段应已由门面对默认值兜底
     * @return 响应
     */
    ChatResponse chat(ChatRequest request);

    /** 是否支持流式；一期 provider 均返回 false，能力位探测留给门面/doctor。 */
    default boolean supportsStreaming() {
        return false;
    }

    /** 轻量探活，默认返回 true；具体 provider 可覆写。 */
    default boolean healthCheck() {
        return true;
    }
}
