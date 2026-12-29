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

package com.zqzqq.bootkits.ai.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 传输无关的 MCP JSON-RPC 处理器：把一条 JSON-RPC 请求转成 JSON-RPC 响应字符串。
 * 支持 {@code initialize}、{@code tools/list}、{@code tools/call}；通知（无 id）返回 null（不应答）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpJsonRpcHandler {

    private final McpToolServer server;
    private final ObjectMapper mapper;

    public McpJsonRpcHandler(McpToolServer server) {
        this(server, new ObjectMapper());
    }

    McpJsonRpcHandler(McpToolServer server, ObjectMapper mapper) {
        this.server = server;
        this.mapper = mapper;
    }

    /**
     * @return 响应 JSON 字符串；对通知返回 {@code null}
     */
    public String handle(String requestLine) {
        if (requestLine == null || requestLine.isBlank()) {
            return null;
        }
        JsonNode request;
        try {
            request = mapper.readTree(requestLine);
        } catch (JsonProcessingException e) {
            return error(null, -32700, "parse error");
        }
        JsonNode id = request.get("id");
        String method = request.path("method").asText("");
        JsonNode params = request.path("params");
        if (method.isEmpty()) {
            return error(id, -32600, "invalid request");
        }
        Object result;
        switch (method) {
            case "initialize" -> result = initialize();
            case "tools/list" -> result = server.listTools();
            case "tools/call" -> result = server.callTool(params.path("name").asText(null), toMap(params.path("arguments")));
            case "ping" -> result = Map.of();
            default -> {
                if (id == null) {
                    // 未知通知，忽略
                    return null;
                }
                return error(id, -32601, "method not found: " + method);
            }
        }
        if (id == null) {
            return null;
        }
        return success(id, result);
    }

    private Map<String, Object> initialize() {
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("tools", Map.of());
        Map<String, Object> serverInfo = new LinkedHashMap<>();
        serverInfo.put("name", "brick-bootkit-ai");
        serverInfo.put("version", "1.0.0");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", "2024-11-05");
        result.put("capabilities", capabilities);
        result.put("serverInfo", serverInfo);
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return Map.of();
        }
        return mapper.convertValue(node, Map.class);
    }

    private String success(JsonNode id, Object result) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", mapper.convertValue(id, Object.class));
        resp.put("result", result);
        return write(resp);
    }

    private String error(JsonNode id, int code, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id == null ? null : mapper.convertValue(id, Object.class));
        resp.put("error", error);
        return write(resp);
    }

    private String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32603,\"message\":\"internal error\"}}";
        }
    }
}
