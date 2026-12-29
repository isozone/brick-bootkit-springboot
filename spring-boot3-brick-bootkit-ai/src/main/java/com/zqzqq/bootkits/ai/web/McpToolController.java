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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * MCP/工具 REST 传输端点（仅在 web 应用装配）：
 * <ul>
 *   <li>{@code GET  /ai/mcp/tools/list} → tools/list</li>
 *   <li>{@code POST /ai/mcp/tools/call} → tools/call，body {@code {name, arguments}}</li>
 * </ul>
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@RestController
@RequestMapping("/ai/mcp")
public class McpToolController {

    private final McpToolServer server;

    public McpToolController(McpToolServer server) {
        this.server = server;
    }

    @GetMapping("/tools/list")
    public Map<String, Object> list() {
        return server.listTools();
    }

    @PostMapping("/tools/call")
    public Map<String, Object> call(@RequestBody CallRequest request) {
        return server.callTool(request.name(), request.arguments());
    }

    /** tools/call 请求体。 */
    public record CallRequest(String name, Map<String, Object> arguments) {
    }
}
