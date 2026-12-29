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

import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 追踪自动配置：仅当 classpath 存在 Micrometer Observation 时装配 {@link AiTracing}；
 * 无 {@link ObservationRegistry} bean 时为无害直通。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
@AutoConfiguration
@ConditionalOnClass(ObservationRegistry.class)
public class AiTracingAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AiTracing aiTracing(ObjectProvider<ObservationRegistry> observationRegistryProvider) {
        return new AiTracing(observationRegistryProvider.getIfAvailable());
    }
}
