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

package com.zqzqq.bootkits.ai.web;

import com.zqzqq.bootkits.ai.mcp.McpJsonRpcHandler;
import com.zqzqq.bootkits.ai.mcp.McpSessionRegistry;
import com.zqzqq.bootkits.ai.observability.AiTracing;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * MCP Streamable HTTP 端点（对齐 dsh mcp-client 的 {@code streamable-http}）：
 * {@code POST /mcp}（JSON-RPC）、{@code GET /mcp}（SSE 下行通知通道）、{@code DELETE /mcp}（结束会话）。
 * initialize 下发 {@code Mcp-Session-Id}；通知返回 202；读取 {@code traceparent} 关联跨进程链路。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@RestController
public class McpHttpController {

    private static final String SESSION_HEADER = "Mcp-Session-Id";

    private final McpJsonRpcHandler handler;
    private final McpSessionRegistry sessions;
    private final AiTracing tracing;

    public McpHttpController(McpJsonRpcHandler handler, McpSessionRegistry sessions) {
        this(handler, sessions, null);
    }

    public McpHttpController(McpJsonRpcHandler handler, McpSessionRegistry sessions, AiTracing tracing) {
        this.handler = handler;
        this.sessions = sessions;
        this.tracing = tracing;
    }

    @PostMapping(value = "/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> post(@RequestBody String body,
                                       @RequestHeader(name = SESSION_HEADER, required = false) String sessionId,
                                       @RequestHeader(name = "traceparent", required = false) String traceparent) {
        String response = tracing != null
                ? tracing.observe("mcp.request", traceparent, () -> handler.handle(body))
                : handler.handle(body);
        boolean initialize = body.contains("\"method\"") && body.contains("initialize")
                && !body.contains("notifications/initialized");
        HttpHeaders headers = new HttpHeaders();
        if (initialize) {
            headers.add(SESSION_HEADER, sessions.newSession());
        } else if (sessionId != null && sessions.has(sessionId)) {
            headers.add(SESSION_HEADER, sessionId);
        }
        if (response == null) {
            return new ResponseEntity<>(headers, HttpStatus.ACCEPTED);
        }
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new ResponseEntity<>(response, headers, HttpStatus.OK);
    }

    /**
     * SSE 下行通道：注册一个 sink；服务端 {@code notifications/*}（如 tools/list_changed）经此推送。
     */
    @GetMapping(value = "/mcp", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestHeader(name = SESSION_HEADER, required = false) String sessionId) {
        SseEmitter emitter = new SseEmitter(0L);
        String sid = sessionId != null && sessions.has(sessionId) ? sessionId : sessions.newSession();
        sessions.addSink(sid, json -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(json));
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        emitter.onCompletion(() -> sessions.remove(sid));
        emitter.onTimeout(emitter::complete);
        return emitter;
    }

    @DeleteMapping("/mcp")
    public ResponseEntity<Void> terminate(@RequestHeader(name = SESSION_HEADER, required = false) String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
        return ResponseEntity.noContent().build();
    }
}
