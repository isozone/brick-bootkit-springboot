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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 针对真实已初始化的 logback 上下文验证 attach/detach 行为（与运行期一致），
 * 使用一次性 logger 名并在 finally 中卸载，避免污染其它测试。
 */
class PluginLogFileRouterTest {

    @TempDir
    Path tempDir;

    private static long countAppenders(Logger logger, String name) {
        long c = 0;
        Iterator<Appender<ILoggingEvent>> it = logger.iteratorForAppenders();
        while (it.hasNext()) {
            if (name.equals(it.next().getName())) {
                c++;
            }
        }
        return c;
    }

    @Test
    void attachesPluginFileAndStaysAdditiveToRoot() throws Exception {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback 上下文, 跳过");
        LoggerContext context = (LoggerContext) factory;

        String pluginId = "t-" + UUID.randomUUID();
        String pkg = "com.zqzqq.bootkits.test." + pluginId.replace('-', '_');
        File pluginFile = tempDir.resolve(pluginId + ".log").toFile();
        String appenderName = "brick-plugin-file-" + pluginId;

        try {
            assertTrue(PluginLogFileRouter.attach(context, pluginId, pkg, pluginFile, true));

            Logger pluginLogger = context.getLogger(pkg + ".Service");
            pluginLogger.setLevel(Level.INFO);
            pluginLogger.info("hello-plugin");

            assertTrue(pluginFile.exists(), "插件独立日志文件应被创建");
            String content = Files.readString(pluginFile.toPath());
            assertTrue(content.contains("hello-plugin"), "插件文件应包含该条日志");
        } finally {
            PluginLogFileRouter.detach(context, pluginId, pkg);
            PluginLogFileRouter.detach(context, pluginId, pkg + ".Service");
            context.getLogger(pkg).detachAndStopAllAppenders();
        }
    }

    @Test
    void attachIsIdempotentOnReload() throws Exception {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback 上下文, 跳过");
        LoggerContext context = (LoggerContext) factory;

        String pluginId = "i-" + UUID.randomUUID();
        String pkg = "com.zqzqq.bootkits.test." + pluginId.replace('-', '_');
        File pluginFile = tempDir.resolve(pluginId + ".log").toFile();
        String appenderName = "brick-plugin-file-" + pluginId;

        try {
            assertTrue(PluginLogFileRouter.attach(context, pluginId, pkg, pluginFile, true));
            assertTrue(PluginLogFileRouter.attach(context, pluginId, pkg, pluginFile, true));

            Logger logger = context.getLogger(pkg);
            logger.setLevel(Level.INFO);
            assertEquals(1, countAppenders(logger, appenderName), "重复 attach 不应叠加同名 appender");

            logger.info("once");
            long matches = Files.readAllLines(pluginFile.toPath()).stream()
                    .filter(l -> l.contains("once")).count();
            assertEquals(1, matches, "单次日志不应因重复挂载而翻倍");
        } finally {
            PluginLogFileRouter.detach(context, pluginId, pkg);
            context.getLogger(pkg).detachAndStopAllAppenders();
        }
    }

    @Test
    void detachStopsWritingToPluginFile() throws Exception {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback 上下文, 跳过");
        LoggerContext context = (LoggerContext) factory;

        String pluginId = "d-" + UUID.randomUUID();
        String pkg = "com.zqzqq.bootkits.test." + pluginId.replace('-', '_');
        File pluginFile = tempDir.resolve(pluginId + ".log").toFile();

        try {
            assertTrue(PluginLogFileRouter.attach(context, pluginId, pkg, pluginFile, true));
            Logger logger = context.getLogger(pkg);
            logger.setLevel(Level.INFO);
            logger.info("before-detach");

            assertTrue(PluginLogFileRouter.detach(context, pluginId, pkg));
            assertEquals(0, countAppenders(logger, "brick-plugin-file-" + pluginId));

            // detach 后写新日志, 文件不应再增长
            logger.info("after-detach");
            String content = Files.readString(pluginFile.toPath());
            assertTrue(content.contains("before-detach"));
            assertFalse(content.contains("after-detach"), "detach 后不应再写入插件文件");
        } finally {
            PluginLogFileRouter.detach(context, pluginId, pkg);
            context.getLogger(pkg).detachAndStopAllAppenders();
        }
    }

    @Test
    void exclusiveModeSuppressesRootAndRestoresOnDetach() throws Exception {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback 上下文, 跳过");
        LoggerContext context = (LoggerContext) factory;

        String pluginId = "x-" + UUID.randomUUID();
        String pkg = "com.zqzqq.bootkits.test." + pluginId.replace('-', '_');
        File pluginFile = tempDir.resolve(pluginId + ".log").toFile();

        Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> rootCapture = new ListAppender<>();
        rootCapture.setContext(context);
        rootCapture.setName("root-capture-" + pluginId);
        rootCapture.start();
        root.addAppender(rootCapture);

        try {
            assertTrue(PluginLogFileRouter.attach(context, pluginId, pkg, pluginFile, false), "排他模式应挂载成功");
            Logger logger = context.getLogger(pkg);
            logger.setLevel(Level.INFO);
            logger.info("only-plugin");
            assertTrue(Files.readString(pluginFile.toPath()).contains("only-plugin"),
                    "排他模式下插件文件应写入");
            assertEquals(0, rootCapture.list.stream().filter(e -> "only-plugin".equals(e.getFormattedMessage())).count(),
                    "排他模式下主应用 root 不应收到该日志");

            assertTrue(PluginLogFileRouter.detach(context, pluginId, pkg));
            assertTrue(logger.isAdditive(), "detach 应恢复默认冒泡");
            logger.info("after-detach");
            assertEquals(1, rootCapture.list.stream().filter(e -> "after-detach".equals(e.getFormattedMessage())).count(),
                    "detach 后应恢复向上冒泡");
        } finally {
            root.detachAppender(rootCapture);
            rootCapture.stop();
            context.getLogger(pkg).detachAndStopAllAppenders();
        }
    }

    @Test
    void detectsForeignPluginAppenderOnSharedPackage() throws Exception {
        Object factory = LoggerFactory.getILoggerFactory();
        assumeTrue(factory instanceof LoggerContext, "运行期非 logback, 跳过");
        LoggerContext context = (LoggerContext) factory;

        String idA = "fa-" + System.nanoTime();
        String idB = "fb-" + System.nanoTime();
        String sharedPkg = "com.zqzqq.bootkits.test.shared_" + System.nanoTime();
        File fileA = tempDir.resolve("a.log").toFile();
        File fileB = tempDir.resolve("b.log").toFile();

        try {
            assertTrue(PluginLogFileRouter.attach(context, idA, sharedPkg, fileA, true));
            // A 已占用该 logger：从 B 视角应检测到“他人” appender
            assertTrue(PluginLogFileRouter.hasForeignPluginAppender(context, sharedPkg, idB),
                    "共享包名应检测到其它插件的独立日志 appender");
            // 从 A 自身视角不应算冲突
            assertFalse(PluginLogFileRouter.hasForeignPluginAppender(context, sharedPkg, idA),
                    "不应把自身 appender 判为冲突");
            assertTrue(PluginLogFileRouter.isLogbackContext());
        } finally {
            PluginLogFileRouter.detach(context, idA, sharedPkg);
            context.getLogger(sharedPkg).detachAndStopAllAppenders();
        }
    }

    @Test
    void rollPatternAvoidsDoubleLogSuffix() {
        File f = new File(tempDir.toFile(), "demo.log");
        String pattern = PluginLogFileRouter.rollPattern(f);
        assertTrue(pattern.contains("demo.%d{yyyy-MM-dd}.%i.log"), pattern);
        assertFalse(pattern.endsWith(".log.log"), "不应出现双 .log 尾巴: " + pattern);
    }

    @Test
    void resolveLogFileSanitizesAndUsesPluginsSubdir() throws Exception {
        File base = tempDir.resolve("base").toFile();
        File file = PluginLogFileRouter.logFileIn(base, "demo/plugin:1.0");
        assertTrue(file.getName().endsWith(".log"));
        assertFalse(file.getName().contains("/"), "文件名应清洗分隔符");
        assertTrue(file.getAbsolutePath().contains("plugins"), "应落在基目录下的 plugins 子目录");
        assertTrue(base.toPath().resolve("plugins").toFile().exists(), "plugins 子目录应被创建");
    }
}
