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

import com.zqzqq.bootkits.common.PackageStructure;
import com.zqzqq.bootkits.core.DefaultPluginInsideInfo;
import com.zqzqq.bootkits.core.PluginInsideInfo;
import com.zqzqq.bootkits.core.descriptor.DefaultInsidePluginDescriptor;
import com.zqzqq.bootkits.core.descriptor.DevPluginDescriptorLoader;
import com.zqzqq.bootkits.core.descriptor.InsidePluginDescriptor;
import com.zqzqq.bootkits.core.descriptor.PluginDescriptorLoader;
import com.zqzqq.bootkits.core.descriptor.PluginType;
import com.zqzqq.bootkits.core.descriptor.decrypt.EmptyPluginDescriptorDecrypt;
import com.zqzqq.bootkits.core.launcher.plugin.PluginInteractive;
import com.zqzqq.bootkits.integration.AutoIntegrationConfiguration;
import com.zqzqq.bootkits.integration.IntegrationConfiguration;
import com.zqzqq.bootkits.spring.MainApplicationContext;
import com.zqzqq.bootkits.spring.extract.DefaultOpExtractFactory;
import com.zqzqq.bootkits.spring.extract.OpExtractFactory;
import com.zqzqq.bootkits.spring.invoke.DefaultInvokeSupperCache;
import com.zqzqq.bootkits.spring.invoke.InvokeSupperCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.lang.reflect.Method;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * PluginInteractive for standalone plugin startup.
 *
 * @author starBlues
 * @since 3.0.0
 * @version 3.1.1
 */
public class PluginOneselfInteractive implements PluginInteractive {

    private static final Logger log = LoggerFactory.getLogger(PluginOneselfInteractive.class);

    private static final String STANDALONE_PLUGIN_ID_KEY = "plugin.standalone.id";
    private static final String STANDALONE_PLUGIN_VERSION_KEY = "plugin.standalone.version";
    private static final String STANDALONE_PLUGIN_BOOTSTRAP_CLASS_KEY = "plugin.standalone.bootstrapClass";
    private static final String STANDALONE_PLUGIN_DESCRIPTION_KEY = "plugin.standalone.description";
    private static final String STANDALONE_PLUGIN_PROVIDER_KEY = "plugin.standalone.provider";
    private static final String STANDALONE_PLUGIN_REQUIRES_KEY = "plugin.standalone.requires";
    private static final String STANDALONE_PLUGIN_LICENSE_KEY = "plugin.standalone.license";
    private static final String STANDALONE_PLUGIN_ARGS_KEY = "plugin.standalone.args";
    private static final String STANDALONE_PLUGIN_CONFIG_FILE_NAME_KEY = "plugin.standalone.configFileName";
    private static final String STANDALONE_PLUGIN_CONFIG_FILE_LOCATION_KEY = "plugin.standalone.configFileLocation";

    private final Class<?> bootstrapClass;
    private final PluginInsideInfo pluginInsideInfo;
    private final MainApplicationContext mainApplicationContext;
    private final IntegrationConfiguration configuration;
    private final InvokeSupperCache invokeSupperCache;
    private final OpExtractFactory opExtractFactory;

    public PluginOneselfInteractive() {
        this(null);
    }

    public PluginOneselfInteractive(Class<?> bootstrapClass) {
        this.bootstrapClass = bootstrapClass;
        this.pluginInsideInfo = createPluginInsideInfo();
        this.mainApplicationContext = new EmptyMainApplicationContext();
        this.configuration = new AutoIntegrationConfiguration();
        this.invokeSupperCache = new DefaultInvokeSupperCache();
        this.opExtractFactory = new DefaultOpExtractFactory();
    }


    @Override
    public InsidePluginDescriptor getPluginDescriptor() {
        return pluginInsideInfo.getPluginDescriptor();
    }

    @Override
    public PluginInsideInfo getPluginInsideInfo() {
        return pluginInsideInfo;
    }

    @Override
    public MainApplicationContext getMainApplicationContext() {
        return mainApplicationContext;
    }

    @Override
    public IntegrationConfiguration getConfiguration() {
        return configuration;
    }

    @Override
    public InvokeSupperCache getInvokeSupperCache() {
        return invokeSupperCache;
    }

    @Override
    public OpExtractFactory getOpExtractFactory() {
        return opExtractFactory;
    }

    private PluginInsideInfo createPluginInsideInfo() {
        Class<?> runnerClass = getRunnerClass();
        InsidePluginDescriptor descriptor = loadFromFileLayout(runnerClass);
        if (descriptor == null) {
            descriptor = loadFromResource(runnerClass);
        }
        if (descriptor != null) {
            return new DefaultPluginInsideInfo(descriptor);
        }
        log.warn("No PLUGIN.META resolved for standalone plugin [{}], fallback to standalone descriptor.", runnerClass.getName());
        return new DefaultPluginInsideInfo(createFallbackDescriptor(runnerClass, fallbackMetaInfPath(runnerClass)));
    }

    private Class<?> getRunnerClass() {
        if (bootstrapClass != null) {
            return bootstrapClass;
        }
        return this.getClass();
    }

    /**
     * 目录/开发态布局：从 classes 根的同级 {@code META-INF} 读取 PLUGIN.META（prepare-meta 产物）。
     * 非 file 协议或读取失败时返回 null，交由后续资源流方式处理。
     */
    private InsidePluginDescriptor loadFromFileLayout(Class<?> runnerClass) {
        try {
            URL classesUrl = runnerClass.getResource("/");
            if (classesUrl == null || !"file".equals(classesUrl.getProtocol())) {
                return null;
            }
            Path parent = Paths.get(classesUrl.toURI()).getParent();
            if (parent == null) {
                return null;
            }
            Path metaInf = parent.resolve(PackageStructure.META_INF_NAME);
            try (PluginDescriptorLoader loader = new DevPluginDescriptorLoader(new EmptyPluginDescriptorDecrypt())) {
                return loader.load(metaInf);
            }
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * jar/打包独立运行布局：以 classloader 资源流读取 {@code META-INF/PLUGIN.META}。
     * 该方式在 {@code java -jar} 下可用，且不依赖 {@code java.io.File}，避免 {@code FileSystemNotFoundException}。
     */
    private InsidePluginDescriptor loadFromResource(Class<?> runnerClass) {
        String[] candidates = new String[]{
                "/" + PackageStructure.META_INF_NAME + "/" + PackageStructure.PLUGIN_META_NAME,
                "/classes/" + PackageStructure.META_INF_NAME + "/" + PackageStructure.PLUGIN_META_NAME
        };
        for (String path : candidates) {
            try (InputStream in = runnerClass.getResourceAsStream(path)) {
                if (in == null) {
                    continue;
                }
                Properties properties = new Properties();
                properties.load(in);
                if (properties.isEmpty()) {
                    continue;
                }
                return buildDescriptorFromProperties(runnerClass, properties);
            } catch (Exception e) {
                // 尝试下一个候选路径
            }
        }
        return null;
    }

    private InsidePluginDescriptor buildDescriptorFromProperties(Class<?> runnerClass, Properties properties) {
        String pluginId = trimToNull(properties.getProperty("plugin.id"));
        if (pluginId == null) {
            pluginId = toPluginId(runnerClass.getSimpleName());
        }
        String pluginVersion = trimToNull(properties.getProperty("plugin.version"));
        if (pluginVersion == null) {
            pluginVersion = "0.0.0-standalone";
        }
        String bootstrapClassName = trimToNull(properties.getProperty("plugin.bootstrapClass"));
        if (bootstrapClassName == null) {
            bootstrapClassName = runnerClass.getName();
        }

        DefaultInsidePluginDescriptor descriptor = new DefaultInsidePluginDescriptor(
                pluginId,
                pluginVersion,
                bootstrapClassName,
                fallbackMetaInfPath(runnerClass)
        );
        applyDescriptorSetter(descriptor, "setType", PluginType.class, PluginType.DEV);
        descriptor.setPluginClassPath("classes");
        applyDescriptorSetter(descriptor, "setDescription", String.class, trimToNull(properties.getProperty("plugin.description")));
        applyDescriptorSetter(descriptor, "setProvider", String.class, trimToNull(properties.getProperty("plugin.provider")));
        descriptor.setProperties(properties);
        return descriptor;
    }

    private Path fallbackMetaInfPath(Class<?> runnerClass) {
        try {
            URL classesUrl = runnerClass.getResource("/");
            if (classesUrl != null && "file".equals(classesUrl.getProtocol())) {
                Path parent = Paths.get(classesUrl.toURI()).getParent();
                if (parent != null) {
                    return parent.resolve(PackageStructure.META_INF_NAME);
                }
            }
        } catch (Exception ignore) {
            // 回退到工作目录
        }
        return Paths.get("").toAbsolutePath();
    }

    private String trimToNull(String value) {
        if (value == null || "".equals(value.trim())) {
            return null;
        }
        return value.trim();
    }

    private InsidePluginDescriptor createFallbackDescriptor(Class<?> runnerClass, Path metaInfPath) {
        String pluginId = read(STANDALONE_PLUGIN_ID_KEY);
        if (pluginId == null) {
            pluginId = toPluginId(runnerClass.getSimpleName());
        }
        String pluginVersion = read(STANDALONE_PLUGIN_VERSION_KEY);
        if (pluginVersion == null) {
            pluginVersion = "0.0.0-standalone";
        }
        String bootstrapClassName = read(STANDALONE_PLUGIN_BOOTSTRAP_CLASS_KEY);
        if (bootstrapClassName == null) {
            bootstrapClassName = runnerClass.getName();
        }

        DefaultInsidePluginDescriptor descriptor = new DefaultInsidePluginDescriptor(
                pluginId,
                pluginVersion,
                bootstrapClassName,
                metaInfPath
        );
        applyDescriptorSetter(descriptor, "setType", PluginType.class, PluginType.DEV);
        descriptor.setPluginClassPath("classes");
        applyDescriptorSetter(descriptor, "setDescription", String.class, read(STANDALONE_PLUGIN_DESCRIPTION_KEY));
        applyDescriptorSetter(descriptor, "setProvider", String.class, read(STANDALONE_PLUGIN_PROVIDER_KEY));
        applyDescriptorSetter(descriptor, "setRequires", String.class, read(STANDALONE_PLUGIN_REQUIRES_KEY));
        applyDescriptorSetter(descriptor, "setLicense", String.class, read(STANDALONE_PLUGIN_LICENSE_KEY));
        descriptor.setArgs(read(STANDALONE_PLUGIN_ARGS_KEY));
        descriptor.setConfigFileName(read(STANDALONE_PLUGIN_CONFIG_FILE_NAME_KEY));
        descriptor.setConfigFileLocation(read(STANDALONE_PLUGIN_CONFIG_FILE_LOCATION_KEY));

        Properties properties = new Properties();
        properties.setProperty("plugin.id", pluginId);
        properties.setProperty("plugin.version", pluginVersion);
        properties.setProperty("plugin.bootstrapClass", bootstrapClassName);
        properties.setProperty("plugin.system.path", metaInfPath.toAbsolutePath().toString());
        descriptor.setProperties(properties);

        return descriptor;
    }

    private String read(String key) {
        String value = System.getProperty(key);
        if (value == null || "".equals(value.trim())) {
            return null;
        }
        return value.trim();
    }

    private String toPluginId(String simpleClassName) {
        if (simpleClassName == null || "".equals(simpleClassName.trim())) {
            return "standalone-plugin";
        }
        String normalized = simpleClassName.replaceAll("Plugin$", "");
        if ("".equals(normalized)) {
            normalized = simpleClassName;
        }
        String kebab = normalized.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase();
        if ("".equals(kebab)) {
            return "standalone-plugin";
        }
        return kebab + "-plugin";
    }

    private void applyDescriptorSetter(DefaultInsidePluginDescriptor descriptor,
                                       String methodName,
                                       Class<?> type,
                                       Object value) {
        if (value == null) {
            return;
        }
        try {
            Method method = descriptor.getClass().getSuperclass().getDeclaredMethod(methodName, type);
            method.setAccessible(true);
            method.invoke(descriptor, value);
        } catch (Exception e) {
            throw new RuntimeException("Failed to apply descriptor field by " + methodName, e);
        }
    }
}
