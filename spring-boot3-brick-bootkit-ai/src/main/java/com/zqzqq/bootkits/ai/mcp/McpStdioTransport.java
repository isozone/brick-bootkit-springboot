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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * MCP stdio 传输：逐行读取 JSON-RPC 请求（stdin），经 {@link McpJsonRpcHandler} 处理，响应写回 stdout 并 flush。
 * 一行一条消息（LSP 风格简化版），适合被 MCP 客户端以子进程方式拉起。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpStdioTransport {

    private final McpJsonRpcHandler handler;

    public McpStdioTransport(McpJsonRpcHandler handler) {
        this.handler = handler;
    }

    /** 读取 {@code in} 的行、逐条处理、写回 {@code out}。EOF 结束。 */
    public void run(InputStream in, PrintStream out) {
        try (BufferedReader reader = new BufferedReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String response = handler.handle(line);
                if (response != null) {
                    out.println(response);
                    out.flush();
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 以进程标准流运行。 */
    public void run() {
        run(System.in, new PrintStream(System.out, true, StandardCharsets.UTF_8));
    }
}
