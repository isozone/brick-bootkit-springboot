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

package com.zqzqq.bootkits.ai.transport;

import com.zqzqq.bootkits.ai.exception.AiException;
import com.zqzqq.bootkits.ai.exception.FailureKind;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HttpJsonClientTest {

    @SuppressWarnings("unchecked")
    private HttpResponse<String> resp(int code, String body) {
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(code);
        when(r.body()).thenReturn(body);
        return r;
    }

    @Test
    void classifyMapsStatuses() {
        assertEquals(FailureKind.AUTH, HttpJsonClient.classify(401));
        assertEquals(FailureKind.AUTH, HttpJsonClient.classify(403));
        assertEquals(FailureKind.RETRYABLE, HttpJsonClient.classify(429));
        assertEquals(FailureKind.RETRYABLE, HttpJsonClient.classify(500));
        assertEquals(FailureKind.RETRYABLE, HttpJsonClient.classify(408));
        assertEquals(FailureKind.CLIENT, HttpJsonClient.classify(400));
        assertEquals(FailureKind.CLIENT, HttpJsonClient.classify(404));
    }

    @Test
    void successReturnsBody() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(200, "{\"ok\":true}")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 0);
        assertEquals("{\"ok\":true}",
                client.postJson("https://x/v1/chat", Map.of("Authorization", "Bearer k"), "{}", "openai-compat"));
        verify(http, times(1)).send(any(), any());
    }

    @Test
    void authNoRetry() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(401, "denied")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 2);
        AiException e = assertThrows(AiException.class,
                () -> client.postJson("https://x/v1/chat", null, "{}", "openai-compat"));
        assertEquals(FailureKind.AUTH, e.getKind());
        verify(http, times(1)).send(any(), any());
    }

    @Test
    void serverErrorRetriesThenThrows() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(503, "busy")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 1);
        AiException e = assertThrows(AiException.class,
                () -> client.postJson("https://x/v1/chat", null, "{}", "openai-compat"));
        assertEquals(FailureKind.RETRYABLE, e.getKind());
        verify(http, times(2)).send(any(), any());
    }

    @Test
    void clientErrorNoRetry() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(400, "bad")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 2);
        AiException e = assertThrows(AiException.class,
                () -> client.postJson("https://x/v1/chat", null, "{}", "openai-compat"));
        assertEquals(FailureKind.CLIENT, e.getKind());
        verify(http, times(1)).send(any(), any());
    }

    @Test
    void honorsRetryAfterHeader() throws Exception {
        HttpClient http = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<String> resp = mock(HttpResponse.class);
        when(resp.statusCode()).thenReturn(503);
        when(resp.body()).thenReturn("{}");
        when(resp.headers()).thenReturn(HttpHeaders.of(Map.of("Retry-After", List.of("0")), (a, b) -> true));
        doReturn(resp).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 1);
        assertThrows(AiException.class, () -> client.postJson("https://x/v1/chat", null, "{}", "openai-compat"));
        verify(http, times(2)).send(any(), any());
    }

    @Test
    void requestTimeoutOverridesDefault() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doReturn(resp(200, "{}")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 0);
        client.postJson("https://x/v1/chat", null, "{}", "openai-compat", Duration.ofMillis(250));
        org.mockito.ArgumentCaptor<java.net.http.HttpRequest> captor =
                org.mockito.ArgumentCaptor.forClass(java.net.http.HttpRequest.class);
        verify(http).send(captor.capture(), any());
        assertEquals(Duration.ofMillis(250), captor.getValue().timeout().orElseThrow());
    }

    @Test
    void ioExceptionRetriesThenFailoverable() throws Exception {
        HttpClient http = mock(HttpClient.class);
        doThrow(new IOException("net down")).when(http).send(any(), any());
        HttpJsonClient client = new HttpJsonClient(http, Duration.ofSeconds(5), 1);
        AiException e = assertThrows(AiException.class,
                () -> client.postJson("https://x/v1/chat", null, "{}", "openai-compat"));
        assertEquals(FailureKind.RETRYABLE, e.getKind());
        verify(http, times(2)).send(any(), any());
    }
}
