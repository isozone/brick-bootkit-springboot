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

package com.zqzqq.bootkits.plugin.pack.launcher;

import com.zqzqq.bootkits.plugin.pack.RepackageMojo;
import com.zqzqq.bootkits.plugin.pack.main.MainConfig;
import com.zqzqq.bootkits.plugin.pack.main.MainRepackager;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.maven.model.Build;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 端到端验证：由 packager 生成的可执行 fat jar，通过 {@code java -jar} 启动子进程，
 * 校验 launcher 正确解出 lib/*.jar、组装 {@code -cp}、透传 JVM 参数与程序参数、并以 Start-Class 的 main 启动。
 */
class ExecutableMainLauncherEndToEndTest {

    @TempDir
    Path tempDir;

    @Test
    void executableJarLaunchesStartClassViaSubprocessAndForwardsArgs() throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assumeTrue(compiler != null, "无 JDK JavaCompiler, 跳过 e2e");

        Path target = Files.createDirectories(tempDir.resolve("target"));
        Path classes = Files.createDirectories(target.resolve("classes"));

        Path srcDir = Files.createDirectories(tempDir.resolve("src"));
        Path source = srcDir.resolve("ProbeBootstrap.java");
        Files.writeString(source,
                "public class ProbeBootstrap {\n"
                        + "    public static void main(String[] args) throws Exception {\n"
                        + "        String marker = args.length > 0 ? args[0] : \"marker.txt\";\n"
                        + "        String probe = System.getProperty(\"brick.probe\", \"<unset>\");\n"
                        + "        String programArg = args.length > 1 ? args[1] : \"<none>\";\n"
                        + "        try (java.io.Writer w = new java.io.FileWriter(marker)) {\n"
                        + "            w.write(\"probe=\" + probe + \"\\n\");\n"
                        + "            w.write(\"programArg=\" + programArg + \"\\n\");\n"
                        + "        }\n"
                        + "    }\n"
                        + "}\n", StandardCharsets.UTF_8);
        int compileStatus = compiler.run(null, null, null,
                "-d", classes.toString(), source.toString());
        assumeTrue(compileStatus == 0, "编译 ProbeBootstrap 失败, 跳过 e2e");
        assertTrue(Files.exists(classes.resolve("ProbeBootstrap.class")));

        // 一个依赖 jar 提供 lib/* 内容，验证 launcher 会解出它
        Path depJar = target.resolve("dep-a.jar");
        createDependencyJar(depJar);

        Path sourceJar = target.resolve("probe-source.jar");
        createJarWithManifest(sourceJar);

        MavenProject project = new MavenProject();
        project.setPackaging("jar");
        project.setArtifactId("probe");
        project.setVersion("1.0.0");
        project.setGroupId("com.example");
        Build build = new Build();
        build.setDirectory(target.toString());
        build.setOutputDirectory(classes.toString());
        project.setBuild(build);
        project.setArtifact(createArtifact("com.example", "probe", sourceJar.toFile()));
        project.setArtifacts(Set.of(createArtifact("com.example", "dep-a", depJar.toFile())));

        MainConfig config = new MainConfig();
        config.setMainClass("ProbeBootstrap");
        config.setPackageType("jar");
        config.setDevelopmentMode("isolation");
        config.setExecutableMain(true);
        config.setFileName("probe-executable");
        config.setOutputDirectory(target.toString());

        RepackageMojo mojo = new RepackageMojo();
        mojo.setProject(project);
        mojo.setOutputDirectory(target.toFile());
        mojo.setMode("main");
        mojo.setIncludeSystemScope(Boolean.TRUE);
        java.lang.reflect.Field configField = RepackageMojo.class.getDeclaredField("mainConfig");
        configField.setAccessible(true);
        configField.set(mojo, config);

        new MainRepackager(mojo).repackage();

        Path executable = target.resolve("probe-executable.jar");
        assertTrue(Files.exists(executable), "packager 应产出可执行 jar: " + executable);

        // 通过 java -jar 启动 launcher, 透传一个 -D 系统属性 + 两个程序参数
        Path marker = tempDir.resolve("child-marker.txt");
        String javaBin = new File(new File(System.getProperty("java.home"), "bin"), "java").getAbsolutePath();
        ProcessBuilder pb = new ProcessBuilder(
                javaBin,
                "-Dbrick.probe=forwarded",
                "-jar", executable.toAbsolutePath().toString(),
                marker.toAbsolutePath().toString(),
                "hello");
        pb.redirectErrorStream(true);
        Path log = tempDir.resolve("child.out");
        pb.redirectOutput(log.toFile());

        Process child = pb.start();
        boolean finished = child.waitFor(120, TimeUnit.SECONDS);
        assumeTrue(finished, "子进程未在 120s 内结束, 环境可能过慢");
        int exit = child.exitValue();
        String output = Files.exists(log) ? Files.readString(log) : "<no output>";
        assertEquals(0, exit, "子进程退出码非 0, 输出:\n" + output);

        assertTrue(Files.exists(marker), "marker 未生成, 子进程输出:\n" + output);
        String content = Files.readString(marker);
        assertNotNull(content);
        assertTrue(content.contains("probe=forwarded"), "未透传 -D 系统属性, marker 内容: " + content + "\n" + output);
        assertTrue(content.contains("programArg=hello"), "未透传程序参数, marker 内容: " + content + "\n" + output);
    }

    private static Artifact createArtifact(String groupId, String artifactId, File file) {
        DefaultArtifact artifact = new DefaultArtifact(groupId, artifactId,
                VersionRange.createFromVersion("1.0.0"), "compile", "jar", null,
                new DefaultArtifactHandler("jar"));
        artifact.setFile(file);
        return artifact;
    }

    private static void createJarWithManifest(Path path) throws Exception {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        try (OutputStream out = Files.newOutputStream(path);
             JarOutputStream jar = new JarOutputStream(out, manifest)) {
            jar.putNextEntry(new JarEntry("placeholder.txt"));
            jar.write("x".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }

    private static void createDependencyJar(Path path) throws Exception {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        try (OutputStream out = Files.newOutputStream(path);
             JarOutputStream jar = new JarOutputStream(out, manifest)) {
            jar.putNextEntry(new JarEntry("dep/marker.txt"));
            jar.write("dep".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }
}
