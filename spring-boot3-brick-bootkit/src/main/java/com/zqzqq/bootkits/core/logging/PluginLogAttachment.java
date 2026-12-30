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

import com.zqzqq.bootkits.core.descriptor.InsidePluginDescriptor;
import com.zqzqq.bootkits.integration.IntegrationConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * 插件独立日志挂载器（从 {@code DefaultPluginLaunchInvolved} 抽出的可测协作类）。
 *
 * <p>职责：依据宿主 {@link IntegrationConfiguration#pluginFollowLog()} 与 {@code plugin.log-exclusive}
 * 动态开关，决定是否为插件挂载独立滚动日志文件，覆盖哪些 logger（bootstrap 包 + 插件声明的
 * {@code plugin.log.packages}，解决 C10 跨包场景），以及 additive/排他（C8）。默认开启（C9）。</p>
 *
 * <p>全程 fail-safe：任何异常吞掉并记 warn，绝不影响插件启动/停止。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public class PluginLogAttachment {

    private static final Logger log = LoggerFactory.getLogger(PluginLogAttachment.class);

    /** 插件在 PLUGIN.META 中声明额外需要独立日志的包（逗号分隔），解决跨包/库日志（C10）。 */
    static final String EXTRA_PACKAGES_KEY = "plugin.log.packages";

    private IntegrationConfiguration configuration;
    private Environment environment;

    public void initialize(Environment environment, IntegrationConfiguration configuration) {
        this.environment = environment;
        this.configuration = configuration;
    }

    /** 插件启动后挂载独立日志文件。 */
    public void onStart(InsidePluginDescriptor descriptor) {
        if (!shouldAttach()) {
            return;
        }
        try {
            String pluginId = descriptor.getPluginId();
            if (!PluginLogFileRouter.isLogbackContext()) {
                log.warn("插件[{}]独立日志文件依赖 logback；当前 SLF4J 绑定非 logback，已跳过（请改用 logback 或 RemotePlugin 独立进程）", pluginId);
                return;
            }
            List<String> loggerNames = resolveLoggerNames(descriptor);
            if (loggerNames.isEmpty()) {
                return;
            }
            org.slf4j.ILoggerFactory factory = org.slf4j.LoggerFactory.getILoggerFactory();
            for (String loggerName : loggerNames) {
                if (PluginLogFileRouter.hasForeignPluginAppender(factory, loggerName, pluginId)) {
                    log.warn("插件[{}]与已加载插件共享包名 logger [{}]，该包日志会重复写入各自独立文件；建议为插件划分独立根包", pluginId, loggerName);
                }
            }
            File baseDir = resolveLogBaseDir();
            boolean exclusive = isExclusive();
            File logFile = PluginLogFileRouter.logFileIn(baseDir, pluginId);
            boolean ok = PluginLogFileRouter.attachLoggers(factory, pluginId, loggerNames, logFile, !exclusive);
            if (ok) {
                log.debug("已为插件[{}]挂载独立日志文件, loggers={}, file={}, exclusive={}",
                        pluginId, loggerNames, logFile, exclusive);
            }
        } catch (Exception e) {
            log.warn("挂载插件独立日志文件失败: {}", e.getMessage());
        }
    }

    /** 插件停止/失败时卸载独立日志 appender。 */
    public void onStop(InsidePluginDescriptor descriptor) {
        if (!shouldAttach()) {
            return;
        }
        try {
            List<String> loggerNames = resolveLoggerNames(descriptor);
            if (loggerNames.isEmpty()) {
                return;
            }
            PluginLogFileRouter.detachLoggers(
                    org.slf4j.LoggerFactory.getILoggerFactory(), descriptor.getPluginId(), loggerNames);
        } catch (Exception e) {
            log.warn("卸载插件独立日志文件失败: {}", e.getMessage());
        }
    }

    /** 判定是否启用：配置可用且未跟随宿主日志。 */
    boolean shouldAttach() {
        return configuration != null && !Boolean.TRUE.equals(configuration.pluginFollowLog());
    }

    /** 宿主环境读取排他开关（不新增绑定配置字段）。 */
    boolean isExclusive() {
        return environment != null
                && Boolean.parseBoolean(environment.getProperty("plugin.log-exclusive", "false"));
    }

    /** bootstrap 所在包 + 插件声明的额外包（去重）。 */
    List<String> resolveLoggerNames(InsidePluginDescriptor descriptor) {
        Set<String> names = new LinkedHashSet<>();
        String bootstrap = descriptor.getPluginBootstrapClass();
        if (!isBlank(bootstrap)) {
            int dot = bootstrap.lastIndexOf('.');
            names.add(dot > 0 ? bootstrap.substring(0, dot) : bootstrap);
        }
        Properties properties = descriptor.getProperties();
        if (properties != null) {
            String extra = properties.getProperty(EXTRA_PACKAGES_KEY);
            if (!isBlank(extra)) {
                for (String pkg : extra.split(",")) {
                    if (!isBlank(pkg)) {
                        names.add(pkg.trim());
                    }
                }
            }
        }
        return new ArrayList<>(names);
    }

    /** 从宿主环境推导日志基目录。 */
    File resolveLogBaseDir() {
        if (environment != null) {
            String path = environment.getProperty("logging.file.path");
            if (!isBlank(path)) {
                return new File(path);
            }
            String name = environment.getProperty("logging.file.name");
            if (!isBlank(name)) {
                File parent = new File(name).getAbsoluteFile().getParentFile();
                if (parent != null) {
                    return parent;
                }
            }
        }
        return new File("").getAbsoluteFile();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
