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
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BatchingEmbeddingModelTest {

    @Test
    void shardsInputsAndReindexesResults() {
        RecordingDelegate delegate = new RecordingDelegate(false);
        EmbeddingResult result = new BatchingEmbeddingModel(delegate, 2).embed(request());
        assertEquals(List.of(2, 2, 1), delegate.batchSizes);
        assertEquals(5, result.embeddings().size());
        for (int i = 0; i < 5; i++) {
            assertEquals(i, result.embeddings().get(i).index());
        }
    }

    @Test
    void rejectsInconsistentDimensions() {
        RecordingDelegate delegate = new RecordingDelegate(true);
        assertThrows(AiException.class, () -> new BatchingEmbeddingModel(delegate, 2).embed(request()));
    }

    private static EmbeddingRequest request() {
        return EmbeddingRequest.builder().inputs(List.of("a", "b", "c", "d", "e")).build();
    }

    private static final class RecordingDelegate implements EmbeddingModel {
        private final List<Integer> batchSizes = new ArrayList<>();
        private final boolean mismatch;
        private final AtomicInteger calls = new AtomicInteger();

        private RecordingDelegate(boolean mismatch) {
            this.mismatch = mismatch;
        }

        @Override
        public String providerId() {
            return "fake";
        }

        @Override
        public String defaultModel() {
            return "fake";
        }

        @Override
        public String defaultEmbeddingModel() {
            return "fake-embed";
        }

        @Override
        public EmbeddingResult embed(EmbeddingRequest request) {
            int call = calls.getAndIncrement();
            batchSizes.add(request.inputs().size());
            int dimension = mismatch && call > 0 ? 3 : 2;
            List<Embedding> embeddings = new ArrayList<>();
            for (int i = 0; i < request.inputs().size(); i++) {
                embeddings.add(new Embedding(i, new float[dimension]));
            }
            return new EmbeddingResult("fake-embed", embeddings, null);
        }
    }
}
