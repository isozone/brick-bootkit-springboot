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

package com.zqzqq.bootkits.ai.provider.openai;

import com.zqzqq.bootkits.ai.config.AiProperties;
import com.zqzqq.bootkits.ai.model.ChatMessage;
import com.zqzqq.bootkits.ai.model.ChatRequest;
import com.zqzqq.bootkits.ai.transport.HttpJsonClient;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenAiContentFormatTest {

    private AiProperties.OpenAiCompat cfg() {
        AiProperties.OpenAiCompat c = new AiProperties.OpenAiCompat();
        c.setBaseUrl("https://api.openai.com/v1");
        c.setApiKey("sk");
        c.setModel("gpt");
        return c;
    }

    private String capturedBodyFor(ChatRequest request) {
        HttpJsonClient http = mock(HttpJsonClient.class);
        when(http.postJson(any(), any(), any(), any(), any())).thenReturn(
                "{\"id\":\"1\",\"model\":\"gpt\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"ok\"},\"finish_reason\":\"stop\"}]}");
        new OpenAiCompatibleProvider(cfg(), http).chat(request);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(http).postJson(any(), any(), body.capture(), any(), any());
        return body.getValue();
    }

    @Test
    void serializesMultimodalParts() {
        String body = capturedBodyFor(ChatRequest.builder()
                .model("gpt")
                .message(ChatMessage.userWithImage("看看这张图", "https://x/y.png"))
                .build());
        assertTrue(body.contains("image_url"));
        assertTrue(body.contains("https://x/y.png"));
    }

    @Test
    void serializesResponseFormat() {
        String body = capturedBodyFor(ChatRequest.builder().model("gpt").userMessage("hi").jsonMode().build());
        assertTrue(body.contains("response_format"));
        assertTrue(body.contains("json_object"));
    }
}
