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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP Streamable HTTP 端点（对齐 dsh mcp-client 的 {@code streamable-http}）：单端点 {@code /mcp}，
 * JSON-RPC over POST，initialize 下发 {@code Mcp-Session-Id}，通知返回 202。
 *
 * <p>说明：以 JSON 响应为主（MCP 允许），不内置 SSE 反向通道；需要服务器主动推送时可用 stdio。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@RestController
public class McpHttpController {

    private static final String SESSION_HEADER = "Mcp-Session-Id";

    private final McpJsonRpcHandler handler;
    private final Map<String, Boolean> sessions = new ConcurrentHashMap<>();

    public McpHttpController(McpJsonRpcHandler handler) {
        this.handler = handler;
    }

    @PostMapping(value = "/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> post(@RequestBody String body,
                                       @RequestHeader(name = SESSION_HEADER, required = false) String sessionId) {
        boolean initialize = body.contains("\"method\"") && body.contains("initialize")
                && !body.contains("notifications/initialized");
        String response = handler.handle(body);
        HttpHeaders headers = new HttpHeaders();
        if (initialize) {
            headers.add(SESSION_HEADER, UUID.randomUUID().toString());
        } else if (sessionId != null && sessions.containsKey(sessionId)) {
            headers.add(SESSION_HEADER, sessionId);
        }
        if (response == null) {
            return new ResponseEntity<>(headers, HttpStatus.ACCEPTED);
        }
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new ResponseEntity<>(response, headers, HttpStatus.OK);
    }

    @DeleteMapping("/mcp")
    public ResponseEntity<Void> terminate(@RequestHeader(name = SESSION_HEADER, required = false) String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mcp")
    public ResponseEntity<String> notImplementedGet() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"SSE stream not supported; use POST /mcp\"}");
    }
}
