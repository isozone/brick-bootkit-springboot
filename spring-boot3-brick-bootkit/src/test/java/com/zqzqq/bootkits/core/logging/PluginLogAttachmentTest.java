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

package com.zqzqq.bootkits.core.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import com.zqzqq.bootkits.core.descriptor.InsidePluginDescriptor;
import com.zqzqq.bootkits.integration.IntegrationConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证 {@link PluginLogAttachment} 的接线逻辑（gate、多包路由 C10、排他 C8、卸载复原），面向真实 logback 上下文。
 */
class PluginLogAttachmentTest {

    @TempDir
    Path tempDir;

    private LoggerContext logback() {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback, 跳过");
        return (LoggerContext) factory;
    }

    private InsidePluginDescriptor descriptor(String id, String bootstrapClass, String extraPackages) {
        InsidePluginDescriptor d = mock(InsidePluginDescriptor.class);
        when(d.getPluginId()).thenReturn(id);
        when(d.getPluginBootstrapClass()).thenReturn(bootstrapClass);
        Properties properties = new Properties();
        if (extraPackages != null) {
            properties.setProperty(PluginLogAttachment.EXTRA_PACKAGES_KEY, extraPackages);
        }
        when(d.getProperties()).thenReturn(properties);
        return d;
    }

    @Test
    void attachesBootstrapAndExtraPackagesAdditiveByDefault() {
        LoggerContext context = logback();
        String id = "att-" + System.nanoTime();
        String bootstrapPkg = "com.acme." + id.replace('-', '_');
        String shared = bootstrapPkg + ".shared";
        String lib = bootstrapPkg + ".lib";

        MockEnvironment env = new MockEnvironment();
        env.setProperty("logging.file.path", tempDir.toString());
        IntegrationConfiguration cfg = mock(IntegrationConfiguration.class);
        when(cfg.pluginFollowLog()).thenReturn(false);

        PluginLogAttachment attachment = new PluginLogAttachment();
        attachment.initialize(env, cfg);
        String appenderName = "brick-plugin-file-" + id;

        try {
            attachment.onStart(descriptor(id, bootstrapPkg + ".Main", shared + "," + lib));

            List<String> loggers = List.of(bootstrapPkg, shared, lib);
            for (String name : loggers) {
                assertNotNull(context.getLogger(name).getAppender(appenderName),
                        name + " 应挂载独立日志 appender");
                assertTrue(context.getLogger(name).isAdditive(), name + " 默认应 additive");
            }
        } finally {
            attachment.onStop(descriptor(id, bootstrapPkg + ".Main", shared + "," + lib));
            for (String name : List.of(bootstrapPkg, shared, lib)) {
                context.getLogger(name).detachAndStopAllAppenders();
            }
        }

        for (String name : List.of(bootstrapPkg, shared, lib)) {
            assertNull(context.getLogger(name).getAppender(appenderName), name + " 卸载后应无 appender");
            assertTrue(context.getLogger(name).isAdditive(), name + " 卸载后应恢复冒泡");
        }
    }

    @Test
    void exclusiveModeSetsNonAdditive() {
        LoggerContext context = logback();
        String id = "ex-" + System.nanoTime();
        String pkg = "com.acme." + id.replace('-', '_');

        MockEnvironment env = new MockEnvironment();
        env.setProperty("logging.file.path", tempDir.toString());
        env.setProperty("plugin.log-exclusive", "true");
        IntegrationConfiguration cfg = mock(IntegrationConfiguration.class);
        when(cfg.pluginFollowLog()).thenReturn(false);

        PluginLogAttachment attachment = new PluginLogAttachment();
        attachment.initialize(env, cfg);
        try {
            attachment.onStart(descriptor(id, pkg + ".Main", null));
            Logger logger = context.getLogger(pkg);
            assertNotNull(logger.getAppender("brick-plugin-file-" + id));
            assertFalse(logger.isAdditive(), "排他模式应关闭向上冒泡");
        } finally {
            attachment.onStop(descriptor(id, pkg + ".Main", null));
            context.getLogger(pkg).detachAndStopAllAppenders();
        }
        assertTrue(context.getLogger(pkg).isAdditive(), "卸载应恢复冒泡");
    }

    @Test
    void disabledWhenFollowHostLog() {
        LoggerContext context = logback();
        String id = "off-" + System.nanoTime();
        String pkg = "com.acme." + id.replace('-', '_');

        MockEnvironment env = new MockEnvironment();
        env.setProperty("logging.file.path", tempDir.toString());
        IntegrationConfiguration cfg = mock(IntegrationConfiguration.class);
        when(cfg.pluginFollowLog()).thenReturn(true);

        PluginLogAttachment attachment = new PluginLogAttachment();
        attachment.initialize(env, cfg);
        attachment.onStart(descriptor(id, pkg + ".Main", null));
        assertNull(context.getLogger(pkg).getAppender("brick-plugin-file-" + id),
                "跟随宿主日志时不应挂载独立文件");
    }
}
