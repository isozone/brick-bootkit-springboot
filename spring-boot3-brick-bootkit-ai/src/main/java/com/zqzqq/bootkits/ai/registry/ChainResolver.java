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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * 依据配置的链（可为空=按能力自动发现）产出有序、去重的 provider 链。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class ChainResolver {

    private final ProviderRegistry registry;

    public ChainResolver(ProviderRegistry registry) {
        this.registry = registry;
    }

    /**
     * @param configuredChain 指定 provider id 顺序；为空则自动发现支持该能力的所有 provider
     * @return 支持该能力、去重、保序的 provider 链
     */
    public List<AiProvider> order(Capability capability, List<String> configuredChain) {
        List<AiProvider> base;
        if (configuredChain == null || configuredChain.isEmpty()) {
            base = registry.providersFor(capability);
        } else {
            base = configuredChain.stream()
                    .map(registry::byId)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .toList();
        }
        LinkedHashSet<AiProvider> ordered = new LinkedHashSet<>();
        for (AiProvider provider : base) {
            if (provider.supports(capability)) {
                ordered.add(provider);
            }
        }
        return List.copyOf(ordered);
    }
}
