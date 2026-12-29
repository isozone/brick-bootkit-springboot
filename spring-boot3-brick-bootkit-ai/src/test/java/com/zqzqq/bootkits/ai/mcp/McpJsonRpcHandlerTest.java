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

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpJsonRpcHandlerTest {

    private McpJsonRpcHandler handler() {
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
        return new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(echo), List.of())));
    }

    @Test
    void initializeReturnsProtocolVersion() {
        String resp = handler().handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}");
        assertTrue(resp.contains("protocolVersion"));
        assertTrue(resp.contains("\"id\":1"));
    }

    @Test
    void toolsListReturnsEcho() {
        String resp = handler().handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        assertTrue(resp.contains("echo"));
    }

    @Test
    void toolsCallExecutes() {
        String resp = handler().handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"echo\",\"arguments\":{\"text\":\"hi\"}}}");
        assertTrue(resp.contains("hi"));
    }

    @Test
    void notificationHasNoResponse() {
        assertNull(handler().handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));
    }

    @Test
    void parseErrorReturnsError() {
        assertTrue(handler().handle("not-json").contains("-32700"));
    }

    @Test
    void unknownMethodReturnsError() {
        assertTrue(handler().handle("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"nope\"}").contains("-32601"));
    }
}
