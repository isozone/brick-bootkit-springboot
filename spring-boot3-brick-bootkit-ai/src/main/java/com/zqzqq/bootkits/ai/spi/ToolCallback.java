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

package com.zqzqq.bootkits.ai.spi;

import java.util.Map;

/**
 * 一个可被大模型调用的工具（B 方案的原子单元）。宿主/插件把某个能力/服务包成 {@code ToolCallback}
 * 注册为 bean 或经 {@link ToolContributor} 贡献，即可被 tool-loop 与 MCP 网关暴露。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface ToolCallback {

    /** 工具名（唯一，模型按此名调用）。 */
    String name();

    /** 给模型的用途说明。 */
    String description();

    /** JSON Schema（参数定义），MCP {@code inputSchema} 与 OpenAI tools.function.parameters 共用。 */
    Map<String, Object> parameterSchema();

    /** 执行工具。
     *  @param arguments 已解析的参数
     *  @return 结果对象（将序列化为文本回传模型）
     */
    Object call(Map<String, Object> arguments);
}
