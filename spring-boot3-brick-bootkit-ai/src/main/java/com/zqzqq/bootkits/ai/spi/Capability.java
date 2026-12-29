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

/**
 * AI 能力类型。一个 provider 可同时支持多种能力（如 OpenAI 兼容支持 CHAT + EMBEDDING）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public enum Capability {
    CHAT,
    EMBEDDING,
    /** 预留：工具调用（M3+）。 */
    TOOL,
    /** 预留：流式对话（M3+）。 */
    STREAMING,
    /** 预留：重排序（M3+）。 */
    RERANK
}
