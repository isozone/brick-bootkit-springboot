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
 * 向量响应。
 *
 * @param model      实际使用的向量模型
 * @param embeddings 与输入顺序一致的向量
 * @param usage      token 用量（部分 provider 可空）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record EmbeddingResult(String model, List<Embedding> embeddings, Usage usage) {

    public EmbeddingResult {
        embeddings = embeddings == null ? List.of() : List.copyOf(embeddings);
    }

    /** 单输入便捷：取第 0 个向量。 */
    public float[] firstVector() {
        return embeddings.isEmpty() ? new float[0] : embeddings.get(0).vector();
    }
}
