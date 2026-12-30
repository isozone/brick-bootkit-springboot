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

package com.zqzqq.bootkits.core.launcher.plugin;

import com.zqzqq.bootkits.integration.AutoIntegrationConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultMainResourcePatternDefinerTest {

    @Test
    void loggingClassesAlwaysComeFromHostRegardlessOfFollowLog() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.refresh();
        try {
            AutoIntegrationConfiguration configuration = new AutoIntegrationConfiguration();
            configuration.setMainPackage("com.example.host");

            configuration.setPluginFollowLog(false);
            assertLoggingPatterns(new DefaultMainResourcePatternDefiner(configuration, context).getIncludePatterns());

            configuration.setPluginFollowLog(true);
            assertLoggingPatterns(new DefaultMainResourcePatternDefiner(configuration, context).getIncludePatterns());
        } finally {
            context.close();
        }
    }

    private void assertLoggingPatterns(java.util.Set<String> patterns) {
        assertTrue(patterns.contains("org/slf4j/**"));
        assertTrue(patterns.contains("ch/qos/logback/**"));
        assertTrue(patterns.contains("org/aspectj/**"));
    }
}
