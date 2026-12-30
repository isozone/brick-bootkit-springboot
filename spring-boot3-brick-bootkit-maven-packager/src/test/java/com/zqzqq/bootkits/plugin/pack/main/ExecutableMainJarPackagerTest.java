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

import com.zqzqq.bootkits.plugin.pack.RepackageMojo;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.maven.model.Build;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ExecutableMainJarPackagerTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldProduceExecutableJarWithRootClassesAndDependencyClasspath() throws Exception {
        Path target = Files.createDirectories(tempDir.resolve("target"));
        Path classes = Files.createDirectories(target.resolve("classes"));
        Path mainClass = classes.resolve("com/example/DemoBootstrap.class");
        Files.createDirectories(mainClass.getParent());
        Files.write(mainClass, "fake-class".getBytes(StandardCharsets.UTF_8));
        Path metaInf = Files.createDirectories(target.resolve("META-INF"));
        Files.write(metaInf.resolve("PLUGIN.META"), "plugin.id=demo-plugin\n".getBytes(StandardCharsets.UTF_8));
        Files.write(metaInf.resolve("RESOURCES.CONF"), "dependencies.index=\n".getBytes(StandardCharsets.UTF_8));

        Path sourceJar = target.resolve("demo.jar");
        createJar(sourceJar);
        Path dependencyJar = target.resolve("dep-a.jar");
        createJar(dependencyJar);
        Path dependencyJarB = target.resolve("dep-b.jar");
        createJar(dependencyJarB);

        MavenProject project = new MavenProject();
        project.setPackaging("jar");
        project.setArtifactId("demo");
        project.setVersion("1.0.0");
        project.setGroupId("com.example");
        Build build = new Build();
        build.setDirectory(target.toString());
        build.setOutputDirectory(classes.toString());
        project.setBuild(build);
        project.setArtifact(createArtifact("com.example", "demo", sourceJar.toFile()));
        project.setArtifacts(Set.of(createArtifact("com.example", "dep-a", dependencyJar.toFile()),
                createArtifact("com.example", "dep-b", dependencyJarB.toFile())));

        MainConfig config = new MainConfig();
        config.setMainClass("com.example.DemoBootstrap");
        config.setPackageType("jar");
        config.setDevelopmentMode("isolation");
        config.setExecutableMain(true);
        config.setFileName("demo-executable");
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

        Path output = target.resolve("demo-executable.jar");
        try (JarFile jar = new JarFile(output.toFile())) {
            assertNotNull(jar.getJarEntry("com/example/DemoBootstrap.class"));
            assertNotNull(jar.getJarEntry("META-INF/PLUGIN.META"));
            assertNotNull(jar.getJarEntry("META-INF/RESOURCES.CONF"));
            assertNotNull(jar.getJarEntry("lib/dep-a.jar"));
            assertNotNull(jar.getJarEntry("lib/dep-b.jar"));
            assertEquals(null, jar.getJarEntry("classes/com/example/DemoBootstrap.class"));

            Manifest manifest = jar.getManifest();
            Attributes attributes = manifest.getMainAttributes();
            assertEquals("com.zqzqq.bootkits.plugin.pack.launcher.ExecutableMainLauncher",
                    attributes.getValue("Main-Class"));
            assertEquals("com.example.DemoBootstrap", attributes.getValue("Start-Class"));
            assertNotNull(jar.getJarEntry("com/zqzqq/bootkits/plugin/pack/launcher/ExecutableMainLauncher.class"));
            // launcher 通过解出的 lib/*.jar 自行组装 classpath，manifest 不再写入 Class-Path。
            assertEquals(null, attributes.getValue("Class-Path"));
            assertEquals(null, attributes.getValue("Development-Mode"));
            assertEquals(null, attributes.getValue("Main-Package-Type"));
        }
    }

    private static Artifact createArtifact(String groupId, String artifactId, java.io.File file) {
        DefaultArtifact artifact = new DefaultArtifact(groupId, artifactId,
                VersionRange.createFromVersion("1.0.0"), "compile", "jar", null,
                new DefaultArtifactHandler("jar"));
        artifact.setFile(file);
        return artifact;
    }

    private static void createJar(Path path) throws Exception {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        try (OutputStream out = Files.newOutputStream(path);
             JarOutputStream jar = new JarOutputStream(out, manifest)) {
            jar.putNextEntry(new JarEntry("marker.txt"));
            jar.write("ok".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }
}
