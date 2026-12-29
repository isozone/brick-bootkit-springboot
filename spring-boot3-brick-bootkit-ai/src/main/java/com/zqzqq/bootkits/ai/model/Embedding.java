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

import java.util.Arrays;

/**
 * 单个向量。toString 对向量做摘要，避免日志刷屏/泄露完整向量。
 *
 * @param index  对应输入序号
 * @param vector 向量值
 * @author brick-bootkit
 * @since 4.1.0
 */
public record Embedding(int index, float[] vector) {

    @Override
    public String toString() {
        int dim = vector == null ? 0 : vector.length;
        String preview = dim == 0 ? "[]" : String.format("[%.4f,%.4f,...,%.4f]", vector[0],
                vector[Math.min(1, dim - 1)], vector[dim - 1]);
        return "Embedding{index=" + index + ", dim=" + dim + ", preview=" + preview + "}";
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Embedding e && index == e.index && Arrays.equals(vector, e.vector);
    }

    @Override
    public int hashCode() {
        return 31 * index + Arrays.hashCode(vector);
    }
}
