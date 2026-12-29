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
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChainResolverTest {

    private AiProvider fake(String id, Capability... caps) {
        return new AiProvider() {
            @Override
            public String providerId() {
                return id;
            }

            @Override
            public String defaultModel() {
                return "m-" + id;
            }

            @Override
            public Set<Capability> capabilities() {
                return Set.of(caps);
            }
        };
    }

    @Test
    void autoDiscoverWhenChainEmpty() {
        ProviderRegistry reg = new ProviderRegistry(List.of(
                fake("a", Capability.CHAT),
                fake("b", Capability.EMBEDDING),
                fake("c", Capability.CHAT, Capability.EMBEDDING)));
        ChainResolver resolver = new ChainResolver(reg);
        List<String> ids = resolver.order(Capability.CHAT, List.of()).stream().map(AiProvider::providerId).toList();
        assertEquals(List.of("a", "c"), ids);
    }

    @Test
    void explicitChainFiltersUnsupportedAndDedups() {
        ProviderRegistry reg = new ProviderRegistry(List.of(
                fake("a", Capability.CHAT),
                fake("b", Capability.EMBEDDING)));
        ChainResolver resolver = new ChainResolver(reg);
        // b 不支持 CHAT，重复 id 去重，未知 id 忽略
        List<String> ids = resolver.order(Capability.CHAT, List.of("b", "a", "a", "zzz"))
                .stream().map(AiProvider::providerId).toList();
        assertEquals(List.of("a"), ids);
    }

    @Test
    void emptyWhenNoneSupport() {
        ProviderRegistry reg = new ProviderRegistry(List.of(fake("a", Capability.CHAT)));
        ChainResolver resolver = new ChainResolver(reg);
        assertEquals(List.of(), resolver.order(Capability.EMBEDDING, List.of()));
    }
}
