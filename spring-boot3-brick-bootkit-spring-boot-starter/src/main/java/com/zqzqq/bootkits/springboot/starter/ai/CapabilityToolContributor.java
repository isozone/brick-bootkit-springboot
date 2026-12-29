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

package com.zqzqq.bootkits.springboot.starter.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.spi.ToolContributor;
import com.zqzqq.bootkits.core.communication.PluginServiceRegistry;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 能力注册表 → 工具桥接：把 {@link PluginServiceRegistry} 已注册的服务接口方法映射为
 * 可被大模型调用的 {@link ToolCallback}（B 方案在 starter 侧的落地，AI 模块本身不依赖框架运行时）。
 *
 * <p>参数名基于编译期可见名（无 {@code -parameters} 时为 {@code arg0..}），schema 与调用一致。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class CapabilityToolContributor implements ToolContributor {

    private final PluginServiceRegistry registry;
    private final ObjectMapper mapper;

    public CapabilityToolContributor(PluginServiceRegistry registry) {
        this(registry, new ObjectMapper());
    }

    CapabilityToolContributor(PluginServiceRegistry registry, ObjectMapper mapper) {
        this.registry = registry;
        this.mapper = mapper;
    }

    @Override
    public List<ToolCallback> tools() {
        List<ToolCallback> out = new ArrayList<>();
        for (Class<?> serviceInterface : registry.getRegisteredInterfaces()) {
            for (Method method : serviceInterface.getDeclaredMethods()) {
                out.add(new ServiceMethodTool(serviceInterface, method, registry, mapper));
            }
        }
        return out;
    }
}
