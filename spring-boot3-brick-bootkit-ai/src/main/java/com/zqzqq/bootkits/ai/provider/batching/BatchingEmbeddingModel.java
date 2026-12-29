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

package com.zqzqq.bootkits.ai.provider.batching;

import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量分片向量装饰器：把大批输入按 {@code maxBatchSize} 切片下发，合并结果，并校验维度一致。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class BatchingEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final int maxBatchSize;

    public BatchingEmbeddingModel(EmbeddingModel delegate) {
        this(delegate, 64);
    }

    public BatchingEmbeddingModel(EmbeddingModel delegate, int maxBatchSize) {
        this.delegate = delegate;
        this.maxBatchSize = maxBatchSize <= 0 ? 64 : maxBatchSize;
    }

    @Override
    public String providerId() {
        return "batching:" + delegate.providerId();
    }

    @Override
    public String defaultModel() {
        return delegate.defaultModel();
    }

    @Override
    public String defaultEmbeddingModel() {
        return delegate.defaultEmbeddingModel();
    }

    @Override
    public Integer dimension() {
        return delegate.dimension();
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        List<String> inputs = request.inputs();
        if (inputs.size() <= maxBatchSize) {
            return delegate.embed(request);
        }
        List<Embedding> merged = new ArrayList<>(inputs.size());
        String model = null;
        int expectedDim = -1;
        for (int start = 0; start < inputs.size(); start += maxBatchSize) {
            List<String> batch = inputs.subList(start, Math.min(inputs.size(), start + maxBatchSize));
            EmbeddingResult part = delegate.embed(
                    new EmbeddingRequest(request.providerId(), request.model(), batch, request.user(), request.timeout()));
            model = part.model() != null ? part.model() : model;
            for (Embedding e : part.embeddings()) {
                int dim = e.vector() == null ? 0 : e.vector().length;
                if (expectedDim < 0) {
                    expectedDim = dim;
                } else if (dim != expectedDim) {
                    throw new AiException("batching", FailureKind.PARSE,
                            "向量维度不一致: 期望 " + expectedDim + " 实得 " + dim);
                }
                merged.add(new Embedding(merged.size(), e.vector()));
            }
        }
        return new EmbeddingResult(model, merged, null);
    }
}
