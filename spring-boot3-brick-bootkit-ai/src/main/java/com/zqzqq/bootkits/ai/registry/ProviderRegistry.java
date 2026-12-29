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

package com.zqzqq.bootkits.ai.registry;

import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.Capability;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * provider 注册表：按 id 索引，支持按能力筛选。宿主/插件提供的 provider bean 会自动汇入。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ProviderRegistry {

    private final Map<String, AiProvider> byId;

    public ProviderRegistry(List<AiProvider> providers) {
        this.byId = new LinkedHashMap<>();
        if (providers != null) {
            for (AiProvider provider : providers) {
                byId.putIfAbsent(provider.providerId(), provider);
            }
        }
    }

    public Optional<AiProvider> byId(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public List<AiProvider> providersFor(Capability capability) {
        return byId.values().stream().filter(p -> p.supports(capability)).toList();
    }

    public Collection<AiProvider> all() {
        return byId.values();
    }

    public int size() {
        return byId.size();
    }
}
