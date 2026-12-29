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
 * MCP/工具网关：把注册表里的工具以 MCP 形状（{@code tools/list} / {@code tools/call}）暴露为纯对象，
 * 由上层（REST/WebFlux/JSON-RPC over stdio 等）自行接传输层。AI 模块保持传输无关、不引入 web 依赖。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpToolServer {

    private final ToolRegistry registry;
    private final ObjectMapper mapper;

    public McpToolServer(ToolRegistry registry) {
        this(registry, new ObjectMapper());
    }

    McpToolServer(ToolRegistry registry, ObjectMapper mapper) {
        this.registry = registry;
        this.mapper = mapper;
    }

    /** MCP tools/list 载荷。 */
    public Map<String, Object> listTools() {
        List<Map<String, Object>> tools = registry.all().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", c.name());
            m.put("description", c.description());
            m.put("inputSchema", c.parameterSchema());
            return m;
        }).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", tools);
        return result;
    }

    /** MCP tools/call 载荷。 */
    public Map<String, Object> callTool(String name, Map<String, Object> arguments) {
        Optional<ToolCallback> callback = registry.byName(name);
        if (callback.isEmpty()) {
            return error("unknown tool: " + name);
        }
        try {
            Object result = callback.get().call(arguments == null ? Map.of() : arguments);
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
