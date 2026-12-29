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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class McpStdioTransportTest {

    @Test
    void readsLinesAndWritesResponses() {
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
        McpStdioTransport transport = new McpStdioTransport(
                new McpJsonRpcHandler(new McpToolServer(new ToolRegistry(List.of(echo), List.of()))));

        String input = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}\n"
                + "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"echo\",\"arguments\":{\"text\":\"ping\"}}}\n";

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        transport.run(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(buffer, true, StandardCharsets.UTF_8));

        String out = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(out.contains("echo"));
        assertTrue(out.contains("ping"));
    }
}
