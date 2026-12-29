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

package com.zqzqq.bootkits.ai.observability;

import com.zqzqq.bootkits.ai.registry.ProviderRegistry;
import com.zqzqq.bootkits.ai.spi.AiProvider;
import com.zqzqq.bootkits.ai.spi.Capability;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiHealthIndicatorTest {

    private AiProvider provider(String id, boolean healthy) {
        return new AiProvider() {
            @Override
            public String providerId() {
                return id;
            }

            @Override
            public String defaultModel() {
                return "m";
            }

            @Override
            public Set<Capability> capabilities() {
                return Set.of(Capability.CHAT);
            }

            @Override
            public boolean healthCheck() {
                return healthy;
            }
        };
    }

    @Test
    void noProviderStatus() {
        Health health = new AiHealthIndicator(new ProviderRegistry(List.of())).health();
        assertEquals("NO_PROVIDER", health.getStatus().getCode());
    }

    @Test
    void upWhenAllHealthy() {
        ProviderRegistry reg = new ProviderRegistry(List.of(provider("a", true), provider("b", true)));
        assertEquals(Status.UP, new AiHealthIndicator(reg).health().getStatus());
    }

    @Test
    void downWhenAnyUnhealthy() {
        ProviderRegistry reg = new ProviderRegistry(List.of(provider("a", true), provider("b", false)));
        assertEquals(Status.DOWN, new AiHealthIndicator(reg).health().getStatus());
    }
}
