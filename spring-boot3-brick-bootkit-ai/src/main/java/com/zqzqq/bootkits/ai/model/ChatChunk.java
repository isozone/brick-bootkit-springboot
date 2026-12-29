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

/**
 * 流式对话增量块。
 *
 * @param content      本次增量文本（可能为空）
 * @param finishReason 结束原因（末块出现，如 stop/length/tool_calls）
 * @param done         是否为终止块
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ChatChunk(String content, String finishReason, boolean done) {

    public static ChatChunk delta(String content) {
        return new ChatChunk(content, null, false);
    }

    public static ChatChunk finish(String finishReason) {
        return new ChatChunk(null, finishReason, true);
    }
}
