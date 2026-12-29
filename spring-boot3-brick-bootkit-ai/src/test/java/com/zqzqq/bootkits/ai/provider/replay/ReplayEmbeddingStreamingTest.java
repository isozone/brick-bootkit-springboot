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

package com.zqzqq.bootkits.ai.provider.replay;

import com.zqzqq.bootkits.ai.model.ChatChunk;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.model.Embedding;
import com.zqzqq.bootkits.ai.model.EmbeddingRequest;
import com.zqzqq.bootkits.ai.model.EmbeddingResult;
import com.zqzqq.bootkits.ai.spi.ChatStreamHandler;
import com.zqzqq.bootkits.ai.spi.EmbeddingModel;
import com.zqzqq.bootkits.ai.spi.StreamingChatModel;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReplayEmbeddingStreamingTest {

    static final class FakeEmbed implements EmbeddingModel {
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
            return new EmbeddingResult("embed-m", List.of(new Embedding(0, new float[]{0.5f, 0.25f})), null);
        }
    }

    static final class FakeStream implements StreamingChatModel {
        @Override
        public String providerId() {
            return "s";
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            return new ChatResponse("x", "m", 0, List.of(), null);
        }

        @Override
        public void stream(ChatRequest request, ChatStreamHandler handler) {
            handler.onChunk(ChatChunk.delta("ab"));
            handler.onChunk(ChatChunk.finish("stop"));
            handler.onComplete();
        }
    }

    @Test
    void recordsAndReplaysEmbedding() throws IOException {
        Path file = Files.createTempFile("brick-ai-emb", ".jsonl");
        try {
            EmbeddingRequest req = EmbeddingRequest.builder().input("hello").build();
            EmbeddingResult original = new RecordingEmbeddingModel(new FakeEmbed(), file).embed(req);
            EmbeddingResult replayed = new ReplayEmbeddingModel(file).embed(req);
            assertEquals(original.embeddings().size(), replayed.embeddings().size());
            assertEquals(original.firstVector()[1], replayed.firstVector()[1], 0.0001);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void recordsAndReplaysStreaming() throws IOException {
        Path file = Files.createTempFile("brick-ai-stream", ".jsonl");
        try {
            ChatRequest req = ChatRequest.builder().model("m").userMessage("hi").build();
            new RecordingStreamingModel(new FakeStream(), file).stream(req, new ChatStreamHandler() {
                @Override
                public void onChunk(ChatChunk c) {
                    // consume during recording
                }
            });

            List<ChatChunk> replayed = new ArrayList<>();
            new ReplayStreamingModel(file).stream(req, new ChatStreamHandler() {
                @Override
                public void onChunk(ChatChunk c) {
                    replayed.add(c);
                }
            });
            assertEquals(2, replayed.size());
            assertEquals("ab", replayed.get(0).content());
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
