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

/**
 * 统一模型调用门面，宿主/插件注入此接口即可调用模型，屏蔽 provider 差异。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface AiGateway {

    /**
     * 显式请求入口。
     *
     * @param request 对话请求
     * @return 对话响应
     */
    ChatResponse chat(ChatRequest request);

    /**
     * 便捷单轮 user 文本调用，套用默认 model/provider。
     *
     * @param userMessage 用户输入
     * @return 对话响应
     */
    default ChatResponse chat(String userMessage) {
        return chat(ChatRequest.builder().message(ChatMessage.user(userMessage)).build());
    }

    /** 当前生效 provider 的诊断信息（不含密钥）。 */
    AiProviderInfo current();
}
