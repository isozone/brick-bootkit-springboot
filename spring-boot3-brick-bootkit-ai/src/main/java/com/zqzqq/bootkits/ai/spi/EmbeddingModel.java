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

import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;

import java.util.Set;

/**
 * 向量（embedding）能力。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface EmbeddingModel extends AiProvider {

    /**
     * 批量文本向量化。
     *
     * @param request 请求，model 为空时 provider 用自身默认向量模型兜底
     * @return 与输入顺序一致的向量结果
     */
    EmbeddingResult embed(EmbeddingRequest request);

    /** 默认向量模型名。 */
    String defaultEmbeddingModel();

    /** 该 provider 输出向量维度（供向量库 schema 一致性校验），未知返回 null。 */
    default Integer dimension() {
        return null;
    }

    @Override
    default Set<Capability> capabilities() {
        return Set.of(Capability.EMBEDDING);
    }
}
