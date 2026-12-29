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

import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.model.ChatChoice;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.ai.spi.ChatModel;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReplayChatModelTest {

    static final class Fake implements ChatModel {
        @Override
        public String providerId() {
            return "fake";
        }

        @Override
        public String defaultModel() {
            return "m";
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            return new ChatResponse("id-1", "m", 42L,
                    List.of(new ChatChoice(0, ChatMessage.assistant("recorded-answer"), "stop")), null);
        }
    }

    @Test
    void recordsThenReplays() throws IOException {
        Path file = Files.createTempFile("brick-ai-replay", ".jsonl");
        try {
            ChatRequest req = ChatRequest.builder().model("m").userMessage("hi").build();
            ChatResponse original = new RecordingChatModel(new Fake(), file).chat(req);

            ReplayChatModel replay = new ReplayChatModel(file);
            ChatResponse back = replay.chat(req);
            assertEquals(original.content(), back.content());
            assertEquals(original.id(), back.id());
            assertEquals(42L, back.created());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void missingRecordingThrows() throws IOException {
        Path file = Files.createTempFile("brick-ai-replay-empty", ".jsonl");
        try {
            ReplayChatModel replay = new ReplayChatModel(file);
            assertThrows(AiException.class, () -> replay.chat(ChatRequest.builder().model("x").userMessage("nope").build()));
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
