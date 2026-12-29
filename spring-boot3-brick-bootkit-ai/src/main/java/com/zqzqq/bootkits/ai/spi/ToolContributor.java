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

import java.util.List;

/**
 * 工具贡献者：把“能力注册表 / 插件服务”等动态来源批量映射成 {@link ToolCallback}。
 * 这是把框架 capability registry 暴露成大模型工具的解耦接缝——实现方可依赖
 * {@code PluginServiceRegistry}/{@code DeviceRegistry}，而 AI 模块本身不反向依赖框架运行时。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface ToolContributor {

    List<ToolCallback> tools();
}
