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

import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpToolServerTest {

    private ToolCallback echo() {
        return new ToolCallback() {
            @Override
            public String name() {
                return "echo";
            }

            @Override
            public String description() {
                return "回显";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object", "properties", Map.of("text", Map.of("type", "string")));
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return arguments.get("text");
            }
        };
    }

    private ToolCallback boom() {
        return new ToolCallback() {
            @Override
            public String name() {
                return "boom";
            }

            @Override
            public String description() {
                return "throws";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                throw new IllegalStateException("kaput");
            }
        };
    }

    private McpToolServer server() {
        return new McpToolServer(new ToolRegistry(List.of(echo(), boom()), List.of()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void listToolsExposesSchema() {
        Map<String, Object> out = server().listTools();
        List<Map<String, Object>> tools = (List<Map<String, Object>>) out.get("tools");
        assertEquals(2, tools.size());
        assertEquals("echo", tools.get(0).get("name"));
        assertNotNull(tools.get(0).get("inputSchema"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void callToolReturnsTextContent() {
        Map<String, Object> out = server().callTool("echo", Map.of("text", "hi"));
        List<Map<String, Object>> content = (List<Map<String, Object>>) out.get("content");
        assertEquals("hi", content.get(0).get("text"));
    }

    @Test
    void unknownToolIsError() {
        Map<String, Object> out = server().callTool("nope", Map.of());
        assertEquals(Boolean.TRUE, out.get("isError"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void toolExceptionIsErrorContent() {
        Map<String, Object> out = server().callTool("boom", Map.of());
        assertTrue((Boolean) out.get("isError"));
        List<Map<String, Object>> content = (List<Map<String, Object>>) out.get("content");
        assertTrue(((String) content.get(0).get("text")).contains("tool error"));
    }
}
