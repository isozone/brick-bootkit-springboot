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

import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class McpNotifierTest {

    @Test
    void broadcastsToolsListChanged() {
        McpSessionRegistry registry = new McpSessionRegistry();
        String sid = registry.newSession();
        List<String> received = new ArrayList<>();
        registry.addSink(sid, received::add);
        McpJsonRpcHandler handler = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        new McpNotifier(handler, registry).notifyToolsChanged();
        assertTrue(received.get(0).contains("notifications/tools/list_changed"));
    }

    @Test
    void broadcastsResourceUpdated() {
        McpSessionRegistry registry = new McpSessionRegistry();
        List<String> received = new ArrayList<>();
        registry.addSink(registry.newSession(), received::add);
        McpJsonRpcHandler handler = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        new McpNotifier(handler, registry).notifyResourceUpdated("file:///a");
        assertTrue(received.get(0).contains("notifications/resources/updated"));
        assertTrue(received.get(0).contains("file:///a"));
    }
}
