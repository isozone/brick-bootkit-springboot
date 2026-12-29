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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * stdio MCP 传输自动配置：{@code plugin.ai.mcp.transport=stdio} 时启动 stdio 循环，
 * 使宿主可被 CosmosBot 的 dsh mcp-client 以子进程方式挂载。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "plugin.ai.mcp", name = "transport", havingValue = "stdio")
public class AiMcpStdioAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public McpStdioTransport aiMcpStdioTransport(McpJsonRpcHandler handler) {
        return new McpStdioTransport(handler);
    }

    @Bean
    @ConditionalOnMissingBean
    public McpStdioRunner aiMcpStdioRunner(McpStdioTransport transport) {
        return new McpStdioRunner(transport);
    }
}
