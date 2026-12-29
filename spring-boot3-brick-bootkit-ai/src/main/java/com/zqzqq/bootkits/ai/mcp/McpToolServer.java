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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * MCP/工具网关（对象层）：{@code tools/list} 与 {@code tools/call}，可挂 {@link ToolGuard} 做权限。
 * 传输无关（REST / stdio 复用）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpToolServer {

    private final ToolRegistry registry;
    private final ToolGuard guard;
    private final ObjectMapper mapper;

    public McpToolServer(ToolRegistry registry) {
        this(registry, null, new ObjectMapper());
    }

    public McpToolServer(ToolRegistry registry, ToolGuard guard) {
        this(registry, guard, new ObjectMapper());
    }

    McpToolServer(ToolRegistry registry, ToolGuard guard, ObjectMapper mapper) {
        this.registry = registry;
        this.guard = guard;
        this.mapper = mapper;
    }

    /** 全部工具描述符（含 annotations）。 */
    public List<Map<String, Object>> toolDescriptors() {
        return registry.all().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", c.name());
            m.put("description", c.description());
            m.put("inputSchema", c.parameterSchema());
            m.put("annotations", c.annotations());
            return m;
        }).toList();
    }

    /** MCP tools/list 载荷（不分页，供 REST 便捷端点使用）。 */
    public Map<String, Object> listTools() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", toolDescriptors());
        return result;
    }

    /** MCP tools/call 载荷。 */
    public Map<String, Object> callTool(String name, Map<String, Object> arguments) {
        Optional<ToolCallback> callback = registry.byName(name);
        if (callback.isEmpty()) {
            return error("unknown tool: " + name);
        }
        ToolCallback tool = callback.get();
        Map<String, Object> args = arguments == null ? Map.of() : arguments;
        if (guard != null) {
            ToolGuard.Decision decision = guard.check(tool, args);
            if (decision == ToolGuard.Decision.DENY) {
                return error("tool not permitted by policy: " + name);
            }
            if (decision == ToolGuard.Decision.REQUIRE_APPROVAL) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("isError", true);
                out.put("content", List.of(Map.of("type", "text",
                        "text", "approval required for tool: " + name)));
                out.put("approvalRequired", true);
                return out;
            }
        }
        try {
            Object result = tool.call(args);
            String text = (result instanceof String s) ? s : writeJson(result);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("content", List.of(Map.of("type", "text", "text", text)));
            return out;
        } catch (RuntimeException | JsonProcessingException e) {
            return error("tool error: " + e.getMessage());
        }
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("isError", true);
        out.put("content", List.of(Map.of("type", "text", "text", message)));
        return out;
    }

    private String writeJson(Object value) throws JsonProcessingException {
        return mapper.writeValueAsString(value);
    }
}
