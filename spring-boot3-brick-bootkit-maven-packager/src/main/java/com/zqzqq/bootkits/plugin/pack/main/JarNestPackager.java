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



package com.zqzqq.bootkits.plugin.pack.main;

import com.zqzqq.bootkits.common.PackageType;
import com.zqzqq.bootkits.plugin.pack.Constant;
import com.zqzqq.bootkits.plugin.pack.RepackageMojo;
import com.zqzqq.bootkits.plugin.pack.Repackager;
import com.zqzqq.bootkits.plugin.pack.utils.CommonUtils;
import com.zqzqq.bootkits.plugin.pack.utils.PackageJar;
import org.apache.commons.io.IOUtils;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import static com.zqzqq.bootkits.common.ManifestKey.*;
import static com.zqzqq.bootkits.common.PackageStructure.*;

/**
 * 嵌套jar打包
 *
 * @author starBlues
 * @since 3.0.0
 * @version 3.1.1
 */
public class JarNestPackager implements Repackager {

    protected final MainConfig mainConfig;
    protected final RepackageMojo repackageMojo;

    protected PackageJar packageJar;

    /** executableMain 模式下记录的 lib 条目，用于生成 Class-Path。 */
    private final List<String> libEntries = new ArrayList<>();

    private JarFile sourceJarFile;

    public JarNestPackager(MainRepackager mainRepackager) {
        this.mainConfig = mainRepackager.getMainConfig();
        this.repackageMojo = mainRepackager.getRepackageMojo();
    }

    @Override
    public void repackage() throws MojoExecutionException, MojoFailureException {
        try {
            sourceJarFile = CommonUtils.getSourceJarFile(repackageMojo.getProject());
            packageJar = new PackageJar(mainConfig.getOutputDirectory(), mainConfig.getFileName());
            writeClasses();
            if (mainConfig.isExecutableMain()) {
                writePreparedMeta();
            }
            writeDependencies();
            writeManifest();
        } catch (Exception e) {
            repackageMojo.getLog().error(e.getMessage(), e);
            throw new MojoFailureException(e);
        } finally {
            IOUtils.closeQuietly(packageJar);
            IOUtils.closeQuietly(sourceJarFile);
        }
    }

    protected void writeManifest() throws Exception {
        Manifest manifest = getManifest();
        packageJar.putDirEntry(META_INF_NAME + SEPARATOR);
        if (mainConfig.isExecutableMain()) {
            writeExecutableManifest(manifest);
        } else {
            packageJar.write(PROD_MANIFEST_PATH, manifest::write);
        }
    }

    /**
     * executableMain 直接输出 manifest 文本，避免 Manifest.write 对已折行的 Class-Path 二次折行。
     */
    private void writeExecutableManifest(Manifest manifest) throws Exception {
        StringBuilder content = new StringBuilder();
        Attributes attributes = manifest.getMainAttributes();
        for (Map.Entry<Object, Object> entry : attributes.entrySet()) {
            String name = entry.getKey().toString();
            if (CLASS_PATH.equalsIgnoreCase(name)) {
                continue;
            }
            appendManifestAttribute(content, name, entry.getValue().toString());
        }
        appendManifestAttribute(content, CLASS_PATH, String.join(" ", libEntries));
        content.append("\r\n");
        packageJar.putInputStreamEntry(PROD_MANIFEST_PATH,
                new ByteArrayInputStream(content.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private void appendManifestAttribute(StringBuilder content, String name, String value) {
        String prefix = name + ": ";
        int lineLimit = 70;
        int offset = 0;
        while (offset < value.length()) {
            int available = lineLimit - prefix.length();
            if (available <= 0) {
                content.append(prefix).append("\r\n");
                prefix = " ";
                available = lineLimit - 1;
            }
            int end = Math.min(value.length(), offset + available);
            content.append(prefix).append(value, offset, end).append("\r\n");
            offset = end;
            prefix = " ";
        }
        if (value.isEmpty()) {
            content.append(prefix).append("\r\n");
        }
    }

    protected Manifest getManifest() throws Exception{
        Manifest manifest = null;
        if(sourceJarFile != null){
            manifest = sourceJarFile.getManifest();
        } else {
            manifest = new Manifest();
        }
        Attributes attributes = manifest.getMainAttributes();
        attributes.putValue(MANIFEST_VERSION, MANIFEST_VERSION_1_0);
        attributes.putValue(BUILD_TIME, CommonUtils.getDateTime());
        attributes.putValue(START_CLASS, mainConfig.getMainClass());

        if (mainConfig.isExecutableMain()) {
            // 可执行 fat jar：由轻量 launcher 解出内嵌依赖并调用 Start-Class（插件主类）。
            attributes.putValue(MAIN_CLASS, com.zqzqq.bootkits.plugin.pack.launcher.ExecutableMainLauncher.class.getName());
        } else {
            attributes.putValue(MAIN_CLASS, MAIN_CLASS_VALUE);
            attributes.putValue(MAIN_PACKAGE_TYPE, PackageType.MAIN_PACKAGE_TYPE_JAR);
            attributes.putValue(DEVELOPMENT_MODE, mainConfig.getDevelopmentMode());
        }

        // 添加jar包title和version属性
        MavenProject mavenProject = this.repackageMojo.getProject();
        attributes.putValue(IMPLEMENTATION_TITLE, mavenProject.getArtifactId());
        attributes.putValue(IMPLEMENTATION_VERSION, mavenProject.getVersion());
        return manifest;
    }

    protected void writeClasses() throws Exception {
        String buildDir = repackageMojo.getProject().getBuild().getOutputDirectory();
        if (mainConfig.isExecutableMain()) {
            // 可执行 fat jar：类置于 jar 根，标准 java -jar 才能定位 Main-Class 与依赖。
            packageJar.copyDirToPackage(new File(buildDir), "");
            writeExecutableLauncher();
        } else {
            packageJar.copyDirToPackage(new File(buildDir), null);
        }
    }

    private void writeExecutableLauncher() throws Exception {
        String className = com.zqzqq.bootkits.plugin.pack.launcher.ExecutableMainLauncher.class.getName();
        String resource = className.replace('.', '/') + ".class";
        try (InputStream in = JarNestPackager.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Cannot find executable launcher class resource: " + resource);
            }
            packageJar.putInputStreamEntry(resource, in);
        }
    }

    /**
     * 将 prepare-meta 生成的插件元文件纳入独立可执行 jar，确保运行时能读取真实 PLUGIN.META。
     */
    private void writePreparedMeta() throws Exception {
        String buildDir = repackageMojo.getProject().getBuild().getDirectory();
        File metaDir = new File(buildDir, META_INF_NAME);
        copyPreparedMeta(metaDir, PLUGIN_META_NAME);
        copyPreparedMeta(metaDir, RESOURCES_DEFINE_NAME);
    }

    private void copyPreparedMeta(File metaDir, String name) throws Exception {
        File source = new File(metaDir, name);
        if (source.isFile()) {
            packageJar.putFileEntry(source, META_INF_NAME + SEPARATOR + name);
        }
    }

    protected void writeDependencies() throws Exception {
        Set<Artifact> dependencies = repackageMojo.getSourceDependencies();
        String libDirEntryName = createLibEntry();
        boolean loaderExtracted = false;
        boolean executableMain = mainConfig.isExecutableMain();
        for (Artifact artifact : dependencies) {
            if(filterArtifact(artifact)){
                continue;
            }
            if(!executableMain && CommonUtils.isPluginFrameworkLoader(artifact)){
                // 非核心loader依赖
                packageJar.copyZipToPackage(artifact.getFile());
                loaderExtracted = true;
            } else {
                String entry = packageJar.writeDependency(artifact.getFile(), libDirEntryName);
                if (executableMain) {
                    libEntries.add(entry);
                }
            }
        }
        // 诊断: loader 未被识别/提取时, 启动会报找不到 SpringMainProdBootstrap
        if (!executableMain && !loaderExtracted && repackageMojo.getLog() != null) {
            repackageMojo.getLog().error(
                    "[brick-bootkit] 未识别到框架 loader 依赖 (期望坐标: "
                            + CommonUtils.PLUGIN_FRAMEWORK_GROUP_ID + ":"
                            + CommonUtils.PLUGIN_FRAMEWORK_LOADER_ARTIFACT_ID
                            + ")。prod 启动将报 '找不到或无法加载主类 "
                            + "com.zqzqq.bootkits.loader.launcher.SpringMainProdBootstrap'。"
                            + "请检查: 1) 主程序是否声明该依赖; 2) fork 改包名时通过 "
                            + "-DbrickBootkit.framework.groupId / "
                            + "-DbrickBootkit.framework.loaderArtifactId 覆盖默认坐标。");
        }
    }

    protected boolean filterArtifact(Artifact artifact) {
        return Constant.filterArtifact(artifact, repackageMojo.getIncludeSystemScope());
    }

    protected String createLibEntry() throws Exception {
        String libDirEntryName = PROD_LIB_PATH;
        packageJar.putDirEntry(libDirEntryName);
        return libDirEntryName;
    }

}

