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

package com.zqzqq.bootkits.ai.model;

import java.util.List;

/**
 * 对话响应。
 *
 * @param id      响应 id
 * @param model   实际使用的模型
 * @param created 创建时间（epoch 秒）
 * @param choices 候选回复列表
 * @param usage   token 用量（部分 provider 可空）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ChatResponse(String id, String model, long created, List<ChatChoice> choices, Usage usage) {

    public ChatResponse {
        choices = choices == null ? List.of() : List.copyOf(choices);
    }

    /** 第一个候选的文本内容，无候选时返回空串。 */
    public String content() {
        return choices.isEmpty() ? "" : choices.get(0).message().content();
    }
}
