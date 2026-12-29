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

import java.util.Set;

/**
 * provider 身份基接口。具体能力由 {@link ChatModel} / {@link EmbeddingModel} 等子接口提供。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface AiProvider {

    /** provider 唯一标识。 */
    String providerId();

    default String name() {
        return providerId();
    }

    /** 该 provider 的默认对话模型（供诊断/doctor 展示）。 */
    String defaultModel();

    /** 该 provider 支持的能力集合。 */
    Set<Capability> capabilities();

    default boolean supports(Capability capability) {
        return capabilities().contains(capability);
    }

    default boolean healthCheck() {
        return true;
    }
}
