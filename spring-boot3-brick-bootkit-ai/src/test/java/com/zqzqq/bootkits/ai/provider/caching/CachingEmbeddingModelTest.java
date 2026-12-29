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
import com.zqzqq.bootkits.ai.tools.InMemoryCache;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CachingEmbeddingModelTest {

    static final class CountingEmbed implements EmbeddingModel {
        int calls;
        final List<String> lastInputs = new ArrayList<>();

        @Override
        public String providerId() {
            return "e";
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public String defaultEmbeddingModel() {
            return "embed-m";
        }

        @Override
        public EmbeddingResult embed(EmbeddingRequest request) {
            calls++;
            lastInputs.clear();
            lastInputs.addAll(request.inputs());
            List<Embedding> out = new ArrayList<>();
            for (int i = 0; i < request.inputs().size(); i++) {
                out.add(new Embedding(i, new float[]{i + 1, 2}));
            }
            return new EmbeddingResult("embed-m", out, null);
        }
    }

    @Test
    void cachesAndOnlyEmbedsMissing() {
        CountingEmbed delegate = new CountingEmbed();
        CachingEmbeddingModel model = new CachingEmbeddingModel(delegate, new InMemoryCache());

        model.embed(EmbeddingRequest.builder().input("a").build());
        assertEquals(1, delegate.calls);
        assertEquals(List.of("a"), delegate.lastInputs);

        model.embed(EmbeddingRequest.builder().input("a").build());
        assertEquals(1, delegate.calls); // 命中缓存

        EmbeddingResult mixed = model.embed(EmbeddingRequest.builder().input("a").input("b").build());
        assertEquals(2, delegate.calls);
        assertEquals(List.of("b"), delegate.lastInputs); // 只请求缺失的
        assertEquals(2, mixed.embeddings().size());
        assertEquals(1f, mixed.embeddings().get(0).vector()[0]);
        assertEquals(1f, mixed.embeddings().get(1).vector()[0]);
    }
}
