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
import com.zqzqq.bootkits.ai.mcp.McpToolServer;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class McpHttpControllerTest {

    private McpHttpController controller() {
        return new McpHttpController(new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of()))));
    }

    @Test
    void initializeAssignsSessionId() {
        ResponseEntity<String> resp = controller().post(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}", null);
        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getHeaders().getFirst("Mcp-Session-Id"));
    }

    @Test
    void notificationReturns202NoBody() {
        ResponseEntity<String> resp = controller().post(
                "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", null);
        assertEquals(202, resp.getStatusCode().value());
    }

    @Test
    void getIsMethodNotAllowed() {
        assertEquals(405, controller().notImplementedGet().getStatusCode().value());
    }
}
