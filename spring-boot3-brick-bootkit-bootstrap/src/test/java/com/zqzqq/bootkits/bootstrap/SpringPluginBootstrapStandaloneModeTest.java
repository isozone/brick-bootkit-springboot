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

package com.zqzqq.bootkits.bootstrap;

import com.zqzqq.bootkits.bootstrap.annotation.OneselfConfig;
import com.zqzqq.bootkits.loader.DevelopmentMode;
import com.zqzqq.bootkits.loader.launcher.DevelopmentModeSetting;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SpringPluginBootstrapStandaloneModeTest {

    @OneselfConfig(developmentMode = DevelopmentMode.ISOLATION)
    static class IsolationBootstrap extends SpringPluginBootstrap {
    }

    static class PlainBootstrap extends SpringPluginBootstrap {
    }

    @AfterEach
    void clearMarker() {
        System.clearProperty(DevelopmentModeSetting.EXECUTABLE_STANDALONE_KEY);
    }

    @Test
    void honorsAnnotationWhenNotExecutableStandalone() {
        System.clearProperty(DevelopmentModeSetting.EXECUTABLE_STANDALONE_KEY);
        assertEquals(DevelopmentMode.ISOLATION,
                SpringPluginBootstrap.standaloneDevelopmentMode(IsolationBootstrap.class));
        assertNull(SpringPluginBootstrap.standaloneDevelopmentMode(PlainBootstrap.class));
    }

    @Test
    void ignoresAnnotationWhenExecutableStandalone() {
        System.setProperty(DevelopmentModeSetting.EXECUTABLE_STANDALONE_KEY, "true");
        // 即便标注 isolation, 独立可执行包也应返回 null(走 oneself, 起真实 Web)
        assertNull(SpringPluginBootstrap.standaloneDevelopmentMode(IsolationBootstrap.class));
    }
}
