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

import com.zqzqq.bootkits.ai.mcp.McpToolServer;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class McpToolControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void delegatesListAndCall() {
        ToolCallback echo = new ToolCallback() {
            @Override
            public String name() {
                return "echo";
            }

            @Override
            public String description() {
                return "echo";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return arguments.get("text");
            }
        };
        McpToolController controller = new McpToolController(new McpToolServer(new ToolRegistry(List.of(echo), List.of())));

        List<Map<String, Object>> tools = (List<Map<String, Object>>) controller.list().get("tools");
        assertEquals("echo", tools.get(0).get("name"));

        Map<String, Object> out = controller.call(new McpToolController.CallRequest("echo", Map.of("text", "hi")));
        List<Map<String, Object>> content = (List<Map<String, Object>>) out.get("content");
        assertEquals("hi", content.get(0).get("text"));
    }
}
