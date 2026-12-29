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
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpToolGuardTest {

    private ToolCallback destructiveTool() {
        return new ToolCallback() {
            @Override
            public String name() {
                return "drop";
            }

            @Override
            public String description() {
                return "danger";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Map<String, Object> annotations() {
                return Map.of("readOnlyHint", false, "destructiveHint", true);
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return "done";
            }
        };
    }

    @Test
    void destructiveRequiresApprovalByDefaultGuard() {
        McpToolServer server = new McpToolServer(new ToolRegistry(List.of(destructiveTool()), List.of()), ToolGuard.defaultGuard());
        Map<String, Object> out = server.callTool("drop", Map.of());
        assertEquals(Boolean.TRUE, out.get("isError"));
        assertTrue(Boolean.TRUE.equals(out.get("approvalRequired")));
    }

    @Test
    void noGuardAllowsDestructive() {
        McpToolServer server = new McpToolServer(new ToolRegistry(List.of(destructiveTool()), List.of()));
        Map<String, Object> out = server.callTool("drop", Map.of());
        assertTrue(!Boolean.TRUE.equals(out.get("isError")));
    }
}
