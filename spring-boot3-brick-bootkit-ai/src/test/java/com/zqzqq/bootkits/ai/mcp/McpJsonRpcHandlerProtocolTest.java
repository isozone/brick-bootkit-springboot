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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.tools.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpJsonRpcHandlerProtocolTest {

    private final ObjectMapper om = new ObjectMapper();

    private ToolCallback tool(String name) {
        return new ToolCallback() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "d";
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return "ok";
            }
        };
    }

    @Test
    void negotiatesRequestedProtocolVersion() throws Exception {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        String resp = h.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
                + "\"params\":{\"protocolVersion\":\"2025-03-26\"}}");
        assertTrue(om.readTree(resp).path("result").path("protocolVersion").asText().equals("2025-03-26"));
        assertTrue(om.readTree(resp).path("result").path("capabilities").path("tools").path("listChanged").asBoolean());
    }

    @Test
    void fallsBackToLatestForUnknownVersion() throws Exception {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        String resp = h.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"9999\"}}");
        assertEquals("2025-06-18", om.readTree(resp).path("result").path("protocolVersion").asText());
    }

    @Test
    void paginatesToolsWithCursor() throws Exception {
        ToolRegistry reg = new ToolRegistry(List.of(tool("a"), tool("b"), tool("c")), List.of());
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(reg), McpResourceProvider.empty(), 2);
        String p1 = h.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
        assertEquals(2, om.readTree(p1).path("result").path("tools").size());
        String cursor = om.readTree(p1).path("result").path("nextCursor").asText();
        assertEquals("2", cursor);
        String p2 = h.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{\"cursor\":\"2\"}}");
        assertEquals(1, om.readTree(p2).path("result").path("tools").size());
        assertTrue(om.readTree(p2).path("result").path("nextCursor").isMissingNode());
    }

    @Test
    void resourcesListAndRead() throws Exception {
        McpResourceProvider provider = new McpResourceProvider() {
            @Override
            public List<Resource> list() {
                return List.of(new Resource("file:///a", "A", "desc", "text/plain"));
            }

            @Override
            public Optional<ResourceContents> read(String uri) {
                return "file:///a".equals(uri) ? Optional.of(new ResourceContents(uri, "text/plain", "hello")) : Optional.empty();
            }
        };
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())), provider, 50);
        String init = h.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}");
        assertTrue(om.readTree(init).path("result").path("capabilities").has("resources"));
        String rl = h.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"resources/list\"}");
        assertEquals("file:///a", om.readTree(rl).path("result").path("resources").get(0).path("uri").asText());
        String rr = h.handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/read\",\"params\":{\"uri\":\"file:///a\"}}");
        assertEquals("hello", om.readTree(rr).path("result").path("contents").get(0).path("text").asText());
        String miss = h.handle("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"resources/read\",\"params\":{\"uri\":\"nope\"}}");
        assertEquals(-32002, om.readTree(miss).path("error").path("code").asInt());
    }

    @Test
    void initializedNotificationIsIgnored() {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        assertNull(h.handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));
    }

    @Test
    void completeSessionConformsToMcpLifecycle() throws Exception {
        McpResourceProvider resources = new McpResourceProvider() {
            @Override
            public List<Resource> list() {
                return List.of(new Resource("file:///a", "A", null, "text/plain"));
            }

            @Override
            public Optional<ResourceContents> read(String uri) {
                return "file:///a".equals(uri) ? Optional.of(new ResourceContents(uri, "text/plain", "hello")) : Optional.empty();
            }
        };
        McpJsonRpcHandler h = new McpJsonRpcHandler(
                new McpToolServer(new ToolRegistry(List.of(tool("echo"), tool("second")), List.of())), resources, 1);

        String init = h.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
                + "\"params\":{\"protocolVersion\":\"2025-03-26\",\"capabilities\":{},\"clientInfo\":{\"name\":\"stub\",\"version\":\"1\"}}}");
        assertEquals("2025-03-26", om.readTree(init).path("result").path("protocolVersion").asText());
        assertNull(h.handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));

        String firstPage = h.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        assertEquals("echo", om.readTree(firstPage).path("result").path("tools").get(0).path("name").asText());
        String next = h.handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/list\",\"params\":{\"cursor\":\""
                + om.readTree(firstPage).path("result").path("nextCursor").asText() + "\"}}");
        assertEquals("second", om.readTree(next).path("result").path("tools").get(0).path("name").asText());

        String call = h.handle("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"echo\",\"arguments\":{}}}");
        assertEquals("ok", om.readTree(call).path("result").path("content").get(0).path("text").asText());

        String list = h.handle("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"resources/list\"}");
        assertEquals("file:///a", om.readTree(list).path("result").path("resources").get(0).path("uri").asText());
    }

    @Test
    void emitsToolsListChangedNotification() {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        assertTrue(h.toolsListChangedNotification().contains("notifications/tools/list_changed"));
    }

    @Test
    void resourcesSubscribeIsAcked() throws Exception {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        String resp = h.handle("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"resources/subscribe\",\"params\":{\"uri\":\"file:///a\"}}");
        assertTrue(om.readTree(resp).has("result"));
        assertTrue(h.subscriptions().contains("file:///a"));
    }

    @Test
    void completionCompleteReturnsEmpty() throws Exception {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        String resp = h.handle("{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"completion/complete\","
                + "\"params\":{\"ref\":{\"type\":\"ref/prompt\",\"name\":\"x\"},\"argument\":{\"name\":\"a\",\"text\":\"b\"}}}");
        assertTrue(om.readTree(resp).path("result").path("completion").has("text"));
    }

    @Test
    void resourceUpdatedNotification() {
        McpJsonRpcHandler h = new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(), List.of())));
        assertTrue(h.resourceUpdatedNotification("file:///a").contains("notifications/resources/updated"));
    }
}
