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
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.util.FileSize;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * 插件独立日志文件路由。
 *
 * <p>在“日志类与主应用同源”的模型下（见 {@code DefaultMainResourcePatternDefiner}），SLF4J 一个 JVM 只有一个全局
 * {@code LoggerContext}。本路由不创建独立后端，而是向<b>共享</b>的 logback 上下文，为某个插件的<b>包名 logger</b>
 * 追加一个可命名的<b>滚动</b>文件 appender，使该插件的日志“额外”写入自己的物理文件；由于 {@code additive=true}，日志
 * 仍会正常向上冒泡到主应用 root（控制台 / 主日志文件 / 控制台“日志查看”按 {@code plugin.id} 过滤的机制不受影响）。</p>
 *
 * <p>滚动策略：按天 + 按大小切割（默认 10MB/文件、保留 7 天、总量上限 1GB），避免无限增长。
 * attach 幂等（先 detach 再挂），close 时 detach，可安全用于热重载。所有方法吞掉异常并返回布尔，
 * 绝不影响插件启动/停止主流程。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public final class PluginLogFileRouter {

    static final String APPENDER_PREFIX = "brick-plugin-file-";
    private static final String DEFAULT_PATTERN =
            "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{40} plugin.id=%X{plugin.id} - %msg%n";
    private static final String DEFAULT_MAX_FILE_SIZE = "10MB";
    private static final int DEFAULT_MAX_HISTORY = 7;
    private static final String DEFAULT_TOTAL_SIZE_CAP = "1GB";

    private PluginLogFileRouter() {
    }

    /**
     * 在给定基目录下解析插件日志文件：{@code <baseDir>/plugins/<pluginId>.log}。
     *
     * @param baseDir 日志基目录（由宿主环境决定，如 logging.file.path）
     * @param pluginId 插件 id
     * @return 目标文件；参数非法或目录创建失败返回 null
     */
    public static File logFileIn(File baseDir, String pluginId) {
        if (baseDir == null || pluginId == null || pluginId.trim().isEmpty()) {
            return null;
        }
        File dir = new File(baseDir, "plugins");
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        return new File(dir, sanitize(pluginId) + ".log");
    }

    /**
     * 依据标准 Spring Boot 日志属性（JVM 系统属性）推导插件日志文件，供无宿主环境（standalone/测试）回退使用。
     *
     * @param pluginId 插件 id
     * @return 目标日志文件；无法确定时返回 null
     */
    public static File resolveLogFile(String pluginId) {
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
        return logFileIn(new File(base), pluginId);
    }

    /** 使用默认 LoggerFactory 绑定 + 系统属性推导目录挂载（standalone/无宿主场景），默认 additive。 */
    public static boolean attachDefault(String pluginId, String loggerName) {
        return attach(LoggerFactory.getILoggerFactory(), pluginId, loggerName, resolveLogFile(pluginId), true);
    }

    /** 使用默认 LoggerFactory 绑定 + 宿主日志基目录挂载（主应用隔离加载场景），默认 additive。 */
    public static boolean attachTo(String pluginId, String loggerName, File baseDir) {
        return attachTo(pluginId, loggerName, baseDir, true);
    }

    /**
     * 宿主基目录 + 显式 additive 语义挂载。
     *
     * @param additive true=插件日志同时冒泡到主应用 root（默认，保留控制台聚合/日志查看）；
     *                 false=排他模式，插件包日志仅进其独立文件（主应用 root 不再收到）
     */
    public static boolean attachTo(String pluginId, String loggerName, File baseDir, boolean additive) {
        return attach(LoggerFactory.getILoggerFactory(), pluginId, loggerName, logFileIn(baseDir, pluginId), additive);
    }

    public static boolean detachDefault(String pluginId, String loggerName) {
        return detach(LoggerFactory.getILoggerFactory(), pluginId, loggerName);
    }

    /**
     * 幂等挂载：先移除同名旧 appender，再向 {@code loggerName} 追加滚动文件 appender。
     *
     * @param additive 是否同时向上冒泡到主应用 root
     */
    public static boolean attach(ILoggerFactory factory, String pluginId, String loggerName, File logFile,
                                 boolean additive) {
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

            RollingFileAppender<ILoggingEvent> appender = new RollingFileAppender<>();
            appender.setContext(context);
            appender.setName(appenderName);
            appender.setFile(logFile.getAbsolutePath());
            appender.setAppend(true);
            appender.setImmediateFlush(true);

            SizeAndTimeBasedRollingPolicy<ILoggingEvent> policy = new SizeAndTimeBasedRollingPolicy<>();
            policy.setContext(context);
            policy.setParent(appender);
            policy.setFileNamePattern(logFile.getAbsolutePath() + ".%d{yyyy-MM-dd}.%i.log");
            policy.setMaxFileSize(FileSize.valueOf(DEFAULT_MAX_FILE_SIZE));
            policy.setMaxHistory(DEFAULT_MAX_HISTORY);
            policy.setTotalSizeCap(FileSize.valueOf(DEFAULT_TOTAL_SIZE_CAP));
            policy.start();
            appender.setRollingPolicy(policy);
            appender.setEncoder(encoder);
            appender.start();
            if (!appender.isStarted()) {
                return false;
            }

            logger.addAppender(appender);
            // additive=true 时保持向上冒泡到主应用 root(控制台/主日志/日志查看不受影响);
            // additive=false 为排他模式, 插件包日志只进独立文件
            logger.setAdditive(additive);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * 卸载 appender 并停止其生命周期, 同时恢复该 logger 的默认冒泡行为,
     * 避免排他模式残留导致插件停止后该包日志仍被抑制。
     */
    public static boolean detach(ILoggerFactory factory, String pluginId, String loggerName) {
        if (!(factory instanceof LoggerContext) || isBlank(pluginId) || isBlank(loggerName)) {
            return false;
        }
        try {
            Logger logger = ((LoggerContext) factory).getLogger(loggerName);
            boolean removed = removeAppender(logger, APPENDER_PREFIX + sanitize(pluginId));
            // 无论是否命中 appender, 都恢复默认冒泡, 防止排他残留
            logger.setAdditive(true);
            return removed;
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
