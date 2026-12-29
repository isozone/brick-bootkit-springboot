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

package com.zqzqq.bootkits.ai.tools;

import com.zqzqq.bootkits.ai.model.ToolSpec;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.spi.ToolContributor;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 工具注册表：汇聚直接注册的 {@link ToolCallback} bean 与 {@link ToolContributor} 贡献的工具，
 * 供 agent 工具循环与 MCP 网关使用。按工具名去重。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ToolRegistry {

    private final Map<String, ToolCallback> byName = new LinkedHashMap<>();

    public ToolRegistry(List<ToolCallback> callbacks, List<ToolContributor> contributors) {
        if (callbacks != null) {
            for (ToolCallback callback : callbacks) {
                byName.putIfAbsent(callback.name(), callback);
            }
        }
        if (contributors != null) {
            for (ToolContributor contributor : contributors) {
                for (ToolCallback callback : contributor.tools()) {
                    byName.putIfAbsent(callback.name(), callback);
                }
            }
        }
    }

    public void register(ToolCallback callback) {
        byName.put(callback.name(), callback);
    }

    public Optional<ToolCallback> byName(String name) {
        return Optional.ofNullable(byName.get(name));
    }

    public Collection<ToolCallback> all() {
        return byName.values();
    }

    public int size() {
        return byName.size();
    }

    /** 转为 LLM 请求侧的工具定义。 */
    public List<ToolSpec> toToolSpecs() {
        return byName.values().stream()
                .map(c -> new ToolSpec(c.name(), c.description(), c.parameterSchema()))
                .toList();
    }
}
