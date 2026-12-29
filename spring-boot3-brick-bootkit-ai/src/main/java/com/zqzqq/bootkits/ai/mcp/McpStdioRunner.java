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

import org.springframework.context.SmartLifecycle;

/**
 * 应用启动后在守护线程运行 stdio MCP 传输（{@code plugin.ai.mcp.transport=stdio} 时装配）。
 * 被 dsh mcp-client 以子进程方式拉起。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpStdioRunner implements SmartLifecycle {

    private final McpStdioTransport transport;
    private volatile boolean running;
    private Thread thread;

    public McpStdioRunner(McpStdioTransport transport) {
        this.transport = transport;
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(() -> {
            try {
                transport.run();
            } catch (RuntimeException ignored) {
                // stdin 关闭或异常：守护线程退出
            }
        }, "brick-ai-mcp-stdio");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
