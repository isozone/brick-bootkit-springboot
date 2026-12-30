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
import com.zqzqq.bootkits.bootstrap.coexist.CoexistAllowAutoConfiguration;
import com.zqzqq.bootkits.bootstrap.launcher.BootstrapLauncher;
import com.zqzqq.bootkits.bootstrap.launcher.BootstrapLauncherFactory;
import com.zqzqq.bootkits.bootstrap.launcher.DefaultBootstrapLauncherFactory;
import com.zqzqq.bootkits.bootstrap.processor.ProcessorContext;
import com.zqzqq.bootkits.bootstrap.processor.SpringPluginProcessor;
import com.zqzqq.bootkits.bootstrap.realize.AutowiredTypeDefiner;
import com.zqzqq.bootkits.core.launcher.plugin.PluginInteractive;
import com.zqzqq.bootkits.loader.launcher.DevelopmentModeSetting;
import com.zqzqq.bootkits.spring.SpringPluginHook;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * 插件引导抽象类。插件入口需集成本抽象类
 *
 * @author starBlues
 * @since 3.0.0
 * @version 3.0.3
 */
public abstract class SpringPluginBootstrap {

    @Getter
    private ProcessorContext.RunMode runMode = ProcessorContext.RunMode.ONESELF;
    @Getter
    private volatile PluginInteractive pluginInteractive;
    @Getter
    private final List<SpringPluginProcessor> customPluginProcessors = new ArrayList<>();
    @Getter
    private final CoexistAllowAutoConfiguration coexistAllowAutoConfiguration = new CoexistAllowAutoConfiguration();

    private final BootstrapLauncherFactory launcherFactory = new DefaultBootstrapLauncherFactory();

    public SpringPluginBootstrap() {
        SpringPluginBootstrapBinder.set(this);
    }

    public final SpringPluginHook run(String[] args){
        return run(this.getClass(), args);
    }

    public final SpringPluginHook run(Class<?> primarySources, String[] args){
        return run(new Class[]{ primarySources }, args);
    }

    public final SpringPluginHook run(Class<?>[] primarySources, String[] args){
        return start(primarySources, args);
    }

    private SpringPluginHook start(Class<?>[] primarySources, String[] args){
        configCoexistAllowAutoConfiguration(this.coexistAllowAutoConfiguration);
        applyStandaloneDevelopmentModeConfig();
        createPluginInteractive();
        addCustomSpringPluginProcessor();
        BootstrapLauncher bootstrapLauncher = launcherFactory.create(this);
        return bootstrapLauncher.launch(primarySources, args);
    }

    public final SpringPluginBootstrap setPluginInteractive(PluginInteractive pluginInteractive) {
        this.pluginInteractive = pluginInteractive;
        this.runMode = ProcessorContext.RunMode.PLUGIN;
        return this;
    }

    public final SpringPluginBootstrap addSpringPluginProcessor(SpringPluginProcessor springPluginProcessor){
        if(springPluginProcessor != null){
            customPluginProcessors.add(springPluginProcessor);
        }
        return this;
    }

    protected final void createPluginInteractive(){
        if(pluginInteractive != null){
            return;
        }
        createPluginInteractiveOfOneself();
    }

    protected final void createPluginInteractiveOfOneself(){
        this.pluginInteractive = new PluginOneselfInteractive(this.getClass());
    }

    private void applyStandaloneDevelopmentModeConfig() {
        if (runMode != ProcessorContext.RunMode.ONESELF) {
            return;
        }
        String mode = standaloneDevelopmentMode(this.getClass());
        if (mode == null || "".equals(mode.trim())) {
            return;
        }
        DevelopmentModeSetting.setStandaloneDevelopmentMode(mode);
    }

    /**
     * 解析 standalone 运行应采用的开发模式：
     * <ul>
     *   <li>独立可执行包（{@code brick.executable.standalone=true}）时返回 null（忽略注解，保持 oneself，可起真实 Web 容器）；</li>
     *   <li>否则返回 {@code @OneselfConfig.developmentMode()}（可能为空串表示跟随默认）。</li>
     * </ul>
     */
    static String standaloneDevelopmentMode(Class<?> bootstrapClass) {
        if (DevelopmentModeSetting.isExecutableStandalone()) {
            return null;
        }
        OneselfConfig oneselfConfig = bootstrapClass.getAnnotation(OneselfConfig.class);
        return oneselfConfig == null ? null : oneselfConfig.developmentMode();
    }


    /**
     * 子类自定义插件SpringPluginProcessor
     */
    protected void addCustomSpringPluginProcessor(){}

    /**
     * 设置 AutowiredTypeDefiner
     * @return AutowiredTypeDefiner
     * @since 3.0.3
     */
    protected AutowiredTypeDefiner autowiredTypeDefiner(){
        return null;
    }

    /**
     * 在Coexist模式下手动配置spring-boot-auto-configuration类
     * @param configuration 配置的类
     */
    protected void configCoexistAllowAutoConfiguration(CoexistAllowAutoConfiguration configuration){

    }

}
