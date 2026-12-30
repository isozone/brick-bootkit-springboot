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
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.FileAppender;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * 插件独立日志文件路由。
 *
 * <p>在“日志类与主应用同源”的模型下（见 {@code DefaultMainResourcePatternDefiner}），SLF4J 一个 JVM 只有一个全局
 * {@code LoggerContext}。本路由不创建独立后端，而是向<b>共享</b>的 logback 上下文，为某个插件的<b>包名 logger</b>
 * 追加一个可命名的滚动文件 appender，使该插件的日志“额外”写入自己的物理文件；由于 {@code additive=true}，日志仍会
 * 正常向上冒泡到主应用 root（控制台 / 主日志文件 / 控制台“日志查看”按 {@code plugin.id} 过滤的机制完全不受影响）。</p>
 *
 * <p>attach 幂等（先 detach 再挂），close 时 detach，可安全用于热重载。所有方法吞掉异常并返回布尔，
 * 绝不影响插件启动/停止主流程。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public final class PluginLogFileRouter {

    static final String APPENDER_PREFIX = "brick-plugin-file-";
    private static final String DEFAULT_PATTERN =
            "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{40} plugin.id=%X{plugin.id} - %msg%n";

    private PluginLogFileRouter() {
    }

    /**
     * 依据标准 Spring Boot 日志属性推导插件日志目录，回退到工作目录下的 {@code logs}。
     *
     * @param pluginId 插件 id
     * @return 目标日志文件；无法确定时返回 null
     */
    public static File resolveLogFile(String pluginId) {
        if (pluginId == null || pluginId.trim().isEmpty()) {
            return null;
        }
        String safeId = sanitize(pluginId);
        String base = System.getProperty("logging.file.path");
        if (isBlank(base)) {
            String name = System.getProperty("logging.file.name");
            if (!isBlank(name)) {
                File parent = new File(name).getAbsoluteFile().getParentFile();
                if (parent != null) {
                    base = parent.getAbsolutePath();
                }
            }
        }
        if (isBlank(base)) {
            base = new File("").getAbsolutePath() + File.separator + "logs";
        }
        File dir = new File(base, "plugins");
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        return new File(dir, safeId + ".log");
    }

    /**
     * 使用默认 {@link LoggerFactory} 绑定挂载插件日志文件 appender。
     *
     * @return 是否成功挂载（非 logback 上下文或异常返回 false）
     */
    public static boolean attachDefault(String pluginId, String loggerName) {
        return attach(LoggerFactory.getILoggerFactory(), pluginId, loggerName, resolveLogFile(pluginId));
    }

    public static boolean detachDefault(String pluginId, String loggerName) {
        return detach(LoggerFactory.getILoggerFactory(), pluginId, loggerName);
    }

    /**
     * 幂等挂载：先移除同名旧 appender，再向 {@code loggerName} 追加滚动文件 appender（additive）。
     */
    public static boolean attach(ILoggerFactory factory, String pluginId, String loggerName, File logFile) {
        if (!(factory instanceof LoggerContext) || isBlank(pluginId) || isBlank(loggerName) || logFile == null) {
            return false;
        }
        try {
            LoggerContext context = (LoggerContext) factory;
            Logger logger = context.getLogger(loggerName);
            String appenderName = APPENDER_PREFIX + sanitize(pluginId);
            removeAppender(logger, appenderName);

            PatternLayoutEncoder encoder = new PatternLayoutEncoder();
            encoder.setContext(context);
            encoder.setPattern(DEFAULT_PATTERN);
            encoder.start();

            FileAppender<ILoggingEvent> appender = new FileAppender<>();
            appender.setContext(context);
            appender.setName(appenderName);
            appender.setFile(logFile.getAbsolutePath());
            appender.setAppend(true);
            appender.setImmediateFlush(true);
            appender.setEncoder(encoder);
            appender.start();
            if (!appender.isStarted()) {
                return false;
            }

            logger.addAppender(appender);
            // 保持向上冒泡, 不改变主应用 root/控制台/日志查看行为
            logger.setAdditive(true);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * 卸载 appender 并停止其生命周期, 避免热重载重复挂载或文件句柄泄漏。
     */
    public static boolean detach(ILoggerFactory factory, String pluginId, String loggerName) {
        if (!(factory instanceof LoggerContext) || isBlank(pluginId) || isBlank(loggerName)) {
            return false;
        }
        try {
            Logger logger = ((LoggerContext) factory).getLogger(loggerName);
            return removeAppender(logger, APPENDER_PREFIX + sanitize(pluginId));
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean removeAppender(Logger logger, String appenderName) {
        Appender<ILoggingEvent> existing = logger.getAppender(appenderName);
        if (existing == null) {
            return false;
        }
        logger.detachAppender(appenderName);
        try {
            existing.stop();
        } catch (Exception ignored) {
            // 停止失败不影响后续
        }
        return true;
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
