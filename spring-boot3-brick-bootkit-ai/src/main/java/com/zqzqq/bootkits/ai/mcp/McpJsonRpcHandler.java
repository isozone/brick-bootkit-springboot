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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 传输无关的 MCP JSON-RPC 处理器。对齐 {@code @modelcontextprotocol/sdk 1.31} 客户端期望：
 * <ul>
 *   <li>initialize 协商协议版本 + capabilities(tools.listChanged / resources) + serverInfo</li>
 *   <li>tools/list 支持 cursor 分页（nextCursor）</li>
 *   <li>tools/call / resources/list / resources/read / prompts/list / ping</li>
 *   <li>通知（无 id）不应答；可生成 notifications/tools/list_changed</li>
 * </ul>
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpJsonRpcHandler {

    private static final Set<String> SUPPORTED_PROTOCOLS =
            Set.of("2024-11-05", "2025-03-26", "2025-06-18");
    private static final String LATEST_PROTOCOL = "2025-06-18";
    private static final int DEFAULT_PAGE_SIZE = 50;

    private final McpToolServer server;
    private final McpResourceProvider resources;
    private final ObjectMapper mapper;
    private final int pageSize;
    private final Set<String> subscriptions = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 已订阅的资源 URI（供服务端决定向谁推送 resources/updated）。 */
    public Set<String> subscriptions() {
        return subscriptions;
    }

    public McpJsonRpcHandler(McpToolServer server) {
        this(server, McpResourceProvider.empty(), new ObjectMapper(), DEFAULT_PAGE_SIZE);
    }

    public McpJsonRpcHandler(McpToolServer server, McpResourceProvider resources, int pageSize) {
        this(server, resources, new ObjectMapper(), pageSize);
    }

    McpJsonRpcHandler(McpToolServer server, McpResourceProvider resources, ObjectMapper mapper, int pageSize) {
        this.server = server;
        this.resources = resources == null ? McpResourceProvider.empty() : resources;
        this.mapper = mapper;
        this.pageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : pageSize;
    }

    /** @return 响应 JSON 字符串；通知返回 {@code null}。 */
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
            case "initialize" -> result = initialize(params);
            case "ping" -> result = Map.of();
            case "tools/list" -> result = toolsList(params);
            case "tools/call" -> result = server.callTool(params.path("name").asText(null), toMap(params.path("arguments")));
            case "resources/list" -> result = resourcesList();
            case "resources/read" -> {
                Map<String, Object> read = resourcesRead(params.path("uri").asText(null));
                if (read == null) {
                    return id == null ? null : error(id, -32002, "resource not found");
                }
                result = read;
            }
            case "prompts/list" -> result = Map.of("prompts", List.of());
            case "completion/complete" -> result = Map.of("completion", Map.of("text", ""));
            case "resources/subscribe" -> {
                String uri = params.path("uri").asText(null);
                if (uri != null) {
                    subscriptions.add(uri);
                }
                result = Map.of();
            }
            case "resources/unsubscribe" -> {
                String uri = params.path("uri").asText(null);
                if (uri != null) {
                    subscriptions.remove(uri);
                }
                result = Map.of();
            }
            case "logging/setLevel" -> result = Map.of();
            case "notifications/initialized", "notifications/cancelled", "notifications/progress" -> {
                return null;
            }
            default -> {
                if (id == null) {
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

    /** 生成 notifications/tools/list_changed 行，供传输层在能力变化时推送。 */
    public String toolsListChangedNotification() {
        Map<String, Object> note = new LinkedHashMap<>();
        note.put("jsonrpc", "2.0");
        note.put("method", "notifications/tools/list_changed");
        return write(note);
    }

    /** 生成 notifications/resources/updated 行。 */
    public String resourceUpdatedNotification(String uri) {
        Map<String, Object> note = new LinkedHashMap<>();
        note.put("jsonrpc", "2.0");
        note.put("method", "notifications/resources/updated");
        note.put("params", Map.of("uri", uri));
        return write(note);
    }

    private Map<String, Object> initialize(JsonNode params) {
        String requested = params.path("protocolVersion").asText(null);
        String negotiated = (requested != null && SUPPORTED_PROTOCOLS.contains(requested)) ? requested : LATEST_PROTOCOL;
        Map<String, Object> toolsCap = new LinkedHashMap<>();
        toolsCap.put("listChanged", true);
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("tools", toolsCap);
        if (!resources.list().isEmpty()) {
            capabilities.put("resources", Map.of("listChanged", true));
        }
        Map<String, Object> serverInfo = new LinkedHashMap<>();
        serverInfo.put("name", "brick-bootkit-ai");
        serverInfo.put("version", "4.1.0");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", negotiated);
        result.put("capabilities", capabilities);
        result.put("serverInfo", serverInfo);
        return result;
    }

    private Map<String, Object> toolsList(JsonNode params) {
        List<Map<String, Object>> all = server.toolDescriptors();
        int offset = parseCursor(params.path("cursor"));
        int to = Math.min(all.size(), offset + pageSize);
        List<Map<String, Object>> page = new ArrayList<>(all.subList(Math.min(offset, all.size()), to));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", page);
        if (to < all.size()) {
            result.put("nextCursor", String.valueOf(to));
        }
        return result;
    }

    private Map<String, Object> resourcesList() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (McpResourceProvider.Resource r : resources.list()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("uri", r.uri());
            m.put("name", r.name());
            if (r.description() != null) {
                m.put("description", r.description());
            }
            if (r.mimeType() != null) {
                m.put("mimeType", r.mimeType());
            }
            list.add(m);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("resources", list);
        return result;
    }

    private Map<String, Object> resourcesRead(String uri) {
        Optional<McpResourceProvider.ResourceContents> content = resources.read(uri);
        if (content.isEmpty()) {
            return null;
        }
        McpResourceProvider.ResourceContents c = content.get();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("uri", c.uri());
        item.put("mimeType", c.mimeType() == null ? "text/plain" : c.mimeType());
        item.put("text", c.text());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contents", List.of(item));
        return result;
    }

    private static int parseCursor(JsonNode cursor) {
        if (cursor == null || cursor.isMissingNode() || cursor.isNull()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(cursor.asText()));
        } catch (NumberFormatException e) {
            return 0;
        }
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
