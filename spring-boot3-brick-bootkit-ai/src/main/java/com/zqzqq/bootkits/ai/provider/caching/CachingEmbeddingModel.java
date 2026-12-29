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

package com.zqzqq.bootkits.ai.provider.caching;

import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import com.zqzqq.bootkits.ai.tools.Cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * 向量缓存装饰器：命中 {@link Cache} 的文本跳过 provider 调用，只把未命中的文本批量下发。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class CachingEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final Cache cache;

    public CachingEmbeddingModel(EmbeddingModel delegate, Cache cache) {
        this.delegate = delegate;
        this.cache = cache;
    }

    @Override
    public String providerId() {
        return "caching:" + delegate.providerId();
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
        String model = request.model() != null ? request.model() : delegate.defaultEmbeddingModel();
        List<String> inputs = request.inputs();
        Embedding[] results = new Embedding[inputs.size()];

        List<String> missingTexts = new ArrayList<>();
        List<Integer> missingIndex = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            String key = cacheKey(model, inputs.get(i));
            Object cached = cache.get(key);
            if (cached instanceof Embedding embedding) {
                results[i] = new Embedding(i, embedding.vector());
            } else {
                missingTexts.add(inputs.get(i));
                missingIndex.add(i);
            }
        }

        if (!missingTexts.isEmpty()) {
            EmbeddingResult fresh = delegate.embed(
                    new EmbeddingRequest(request.providerId(), model, missingTexts, request.user(), request.timeout()));
            List<Embedding> vectors = fresh.embeddings();
            for (int j = 0; j < missingIndex.size(); j++) {
                if (j >= vectors.size()) {
                    continue;
                }
                int originalIndex = missingIndex.get(j);
                Embedding embedding = new Embedding(originalIndex, vectors.get(j).vector());
                results[originalIndex] = embedding;
                cache.put(cacheKey(model, inputs.get(originalIndex)), embedding);
            }
        }

        List<Embedding> ordered = new ArrayList<>(inputs.size());
        for (int i = 0; i < results.length; i++) {
            ordered.add(results[i] != null ? results[i] : new Embedding(i, new float[0]));
        }
        return new EmbeddingResult(model, ordered, null);
    }

    private static String cacheKey(String model, String text) {
        return sha256Hex(model + "" + text);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
