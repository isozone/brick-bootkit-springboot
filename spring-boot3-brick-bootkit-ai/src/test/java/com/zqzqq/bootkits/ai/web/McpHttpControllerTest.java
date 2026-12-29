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
import com.zqzqq.bootkits.ai.mcp.McpToolServer;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpHttpControllerTest {

    private McpJsonRpcHandler handler() {
        return new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
    }

    @Test
    void initializeCreatesSession() {
        McpSessionRegistry registry = new McpSessionRegistry();
        McpHttpController controller = new McpHttpController(handler(), registry);
        ResponseEntity<String> resp = controller.post(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}", null, null);
        assertEquals(200, resp.getStatusCode().value());
        String sid = resp.getHeaders().getFirst("Mcp-Session-Id");
        assertNotNull(sid);
        assertTrue(registry.has(sid));
    }

    @Test
    void notificationReturns202() {
        McpHttpController controller = new McpHttpController(handler(), new McpSessionRegistry());
        ResponseEntity<String> resp = controller.post(
                "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", null, "00-trace-span-01");
        assertEquals(202, resp.getStatusCode().value());
    }

    @Test
    void getReturnsSseEmitter() {
        McpHttpController controller = new McpHttpController(handler(), new McpSessionRegistry());
        SseEmitter emitter = controller.stream(null);
        assertNotNull(emitter);
    }

    @Test
    void deleteTerminates() {
        McpSessionRegistry registry = new McpSessionRegistry();
        String sid = registry.newSession();
        McpHttpController controller = new McpHttpController(handler(), registry);
        assertEquals(204, controller.terminate(sid).getStatusCode().value());
        assertEquals(false, registry.has(sid));
    }
}
