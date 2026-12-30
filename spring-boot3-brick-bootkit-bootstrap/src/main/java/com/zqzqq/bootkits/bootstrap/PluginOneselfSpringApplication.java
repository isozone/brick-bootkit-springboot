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

import com.zqzqq.bootkits.bootstrap.processor.ProcessorContext;
import com.zqzqq.bootkits.bootstrap.processor.SpringPluginProcessor;
import com.zqzqq.bootkits.bootstrap.processor.oneself.ConfigureMainPluginEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 插件自己启动的SpringApplication
 *
 * @author starBlues
 * @version 3.1.0
 * @since 3.0.4
 */
public class PluginOneselfSpringApplication extends SpringApplication {

    private final Logger logger = LoggerFactory.getLogger(PluginSpringApplication.class);

    protected final SpringPluginProcessor pluginProcessor;
    protected final ProcessorContext processorContext;

    private final ConfigurePluginEnvironment configurePluginEnvironment;
    private final GenericApplicationContext applicationContext;


    public PluginOneselfSpringApplication(SpringPluginProcessor pluginProcessor,
                                          ProcessorContext processorContext,
                                          Class<?>... primarySources) {
        super(primarySources);
        this.pluginProcessor = pluginProcessor;
        this.processorContext = processorContext;
        this.configurePluginEnvironment = new ConfigurePluginEnvironment(processorContext);
        applyStandaloneWebApplicationType();
        this.applicationContext = getApplicationContext();
    }

    /**
     * 独立(oneself)启动时允许显式指定 Web 类型：
     * {@code -Dplugin.standalone.web=NONE|SERVLET|REACTIVE}。
     * 未设置时沿用 Spring Boot 自动探测（存在 servlet 依赖即真实起内嵌容器），
     * 使单插件在打包独立运行时既可对外提供 HTTP，也可作为后台服务以 NONE 运行。
     */
    private void applyStandaloneWebApplicationType() {
        WebApplicationType type = parseStandaloneWebApplicationType(System.getProperty("plugin.standalone.web"));
        if (type != null) {
            setWebApplicationType(type);
        }
    }

    /**
     * 解析 {@code plugin.standalone.web} 值，非法/空返回 null（表示保持自动探测）。
     *
     * @param configured 原始配置值
     * @return WebApplicationType 或 null
     */
    static WebApplicationType parseStandaloneWebApplicationType(String configured) {
        if (configured == null || "".equals(configured.trim())) {
            return null;
        }
        try {
            return WebApplicationType.valueOf(configured.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    protected GenericApplicationContext getApplicationContext() {
        return (GenericApplicationContext) super.createApplicationContext();
    }

    @Override
    protected void configureEnvironment(ConfigurableEnvironment environment, String[] args) {
        super.configureEnvironment(environment, args);
        configurePluginEnvironment.configureEnvironment(environment, args);
        new ConfigureMainPluginEnvironment(processorContext).configureEnvironment(environment, args);
    }

    @Override
    protected void bindToSpringApplication(ConfigurableEnvironment environment) {
        super.bindToSpringApplication(environment);
        configurePluginEnvironment.logProfiles(environment);
    }

    @Override
    protected ConfigurableApplicationContext createApplicationContext() {
        return this.applicationContext;
    }

    @Override
    public ConfigurableApplicationContext run(String... args) {
        try {
            processorContext.setApplicationContext(this.applicationContext);
            PluginContextHolder.initialize(processorContext);
            pluginProcessor.initialize(processorContext);
            return super.run(args);
        } catch (Exception e) {
            pluginProcessor.failure(processorContext);
            logger.debug("启动插件[{}]失败. {}",
                    processorContext.getPluginDescriptor().getPluginId(),
                    e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    @Override
    protected void refresh(ConfigurableApplicationContext applicationContext) {
        pluginProcessor.refreshBefore(processorContext);
        super.refresh(applicationContext);
        pluginProcessor.refreshAfter(processorContext);
    }

}

