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
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.RestController;

/**
 * MCP REST 传输自动配置：仅当 web 应用、classpath 有 spring-web、且存在 {@link McpToolServer} 时装配控制器。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnClass(RestController.class)
@ConditionalOnWebApplication
@ConditionalOnBean(McpToolServer.class)
public class AiMcpWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public McpToolController mcpToolController(McpToolServer server) {
        return new McpToolController(server);
    }

    @Bean
    @ConditionalOnMissingBean
    public McpHttpController mcpHttpController(com.zqzqq.bootkits.ai.mcp.McpJsonRpcHandler handler,
                                               com.zqzqq.bootkits.ai.mcp.McpSessionRegistry sessions,
                                               org.springframework.beans.factory.ObjectProvider<com.zqzqq.bootkits.ai.observability.AiTracing> tracingProvider) {
        return new McpHttpController(handler, sessions, tracingProvider.getIfAvailable());
    }
}
