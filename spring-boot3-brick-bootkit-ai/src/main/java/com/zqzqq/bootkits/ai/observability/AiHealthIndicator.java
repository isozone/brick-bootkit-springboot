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
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 健康指示器，接入 Actuator /actuator/health。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public class AiHealthIndicator implements HealthIndicator {

    private final ProviderRegistry registry;

    public AiHealthIndicator(ProviderRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Health health() {
        if (registry.size() == 0) {
            return Health.status("NO_PROVIDER").withDetail("providers", "none").build();
        }
        List<String> detail = new ArrayList<>();
        boolean all = true;
        for (AiProvider provider : registry.all()) {
            boolean ok;
            try {
                ok = provider.healthCheck();
            } catch (RuntimeException e) {
                ok = false;
            }
            all &= ok;
            detail.add(provider.providerId() + ":" + (ok ? "UP" : "DOWN"));
        }
        Health.Builder builder = all ? Health.up() : Health.down();
        return builder.withDetail("providers", detail).build();
    }
}
