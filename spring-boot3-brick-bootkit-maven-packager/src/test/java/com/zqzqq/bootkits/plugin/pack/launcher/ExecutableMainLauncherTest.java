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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutableMainLauncherTest {

    @TempDir
    Path tempDir;

    @Test
    void forwardsVmArgsAndFiltersClasspathJar() {
        List<String> vmArgs = Arrays.asList(
                "-Dspring.profiles.active=prod",
                "-Xmx256m",
                "-cp", "should-not-forward",
                "-classpath", "should-not-forward-2",
                "-jar", "should-not-forward-3",
                "-javaagent:probe.jar");

        List<String> command = ExecutableMainLauncher.buildCommand(
                "/opt/jdk/bin/java",
                "/tmp/app-standalone.jar",
                "/tmp/extracted",
                "com.example.demo.DemoBootstrap",
                vmArgs,
                new String[]{"arg1", "arg2"});

        assertEquals("/opt/jdk/bin/java", command.get(0));
        assertTrue(command.contains("-Dspring.profiles.active=prod"));
        assertTrue(command.contains("-Xmx256m"));
        assertTrue(command.contains("-javaagent:probe.jar"));
        assertFalse(command.contains("should-not-forward"));
        assertFalse(command.contains("should-not-forward-2"));
        assertFalse(command.contains("should-not-forward-3"));

        // -cp 与 classpath 内容位于命令中：lib 目录通配符 + 主 jar
        int cpIndex = command.indexOf("-cp");
        assertTrue(cpIndex > 0);
        String classpath = command.get(cpIndex + 1);
        assertTrue(classpath.contains("/tmp/app-standalone.jar"));
        assertTrue(classpath.contains(File.pathSeparator));
        assertTrue(classpath.endsWith(File.separator + "*"));

        // Start-Class 紧随 classpath 之后
        assertEquals("com.example.demo.DemoBootstrap", command.get(cpIndex + 2));
        // 程序参数最后
        assertEquals(command.size() - 2, command.indexOf("arg1"));
        assertEquals(command.size() - 1, command.indexOf("arg2"));
    }

    @Test
    void buildCommandStripsAmbientDevelopmentMode() {
        List<String> vmArgs = Arrays.asList(
                "-Dplugin.developmentMode=isolation",
                "-Dspring-boot3-brick-bootkit.developmentMode=coexist",
                "-DdevelopmentMode=coexist",
                "-Dkeep.me=1");
        List<String> command = ExecutableMainLauncher.buildCommand(
                "java", "/apps/a-standalone.jar", "/tmp/lib", "com.x.Bootstrap",
                vmArgs, new String[]{});
        assertFalse(command.contains("-Dplugin.developmentMode=isolation"));
        assertFalse(command.contains("-Dspring-boot3-brick-bootkit.developmentMode=coexist"));
        assertFalse(command.contains("-DdevelopmentMode=coexist"));
        assertTrue(command.contains("-Dkeep.me=1"), "无关系统属性应保留");
    }

    @Test
    void isDevelopmentModePropDetectsKeys() {
        assertTrue(ExecutableMainLauncher.isDevelopmentModeProp("-Dplugin.developmentMode=x"));
        assertTrue(ExecutableMainLauncher.isDevelopmentModeProp("-DdevelopmentMode"));
        assertFalse(ExecutableMainLauncher.isDevelopmentModeProp("-Dother=value"));
        assertFalse(ExecutableMainLauncher.isDevelopmentModeProp("-Xmx256m"));
    }

    @Test
    void stableKeyIsDeterministicAndJarSpecific() throws Exception {
        String a1 = ExecutableMainLauncher.stableKey("/apps/demo-standalone.jar");
        String a2 = ExecutableMainLauncher.stableKey("/apps/demo-standalone.jar");
        String b = ExecutableMainLauncher.stableKey("/apps/other-standalone.jar");
        assertEquals(a1, a2, "同一 jar 路径应得到稳定目录名");
        assertEquals(16, a1.length());
        assertNotEquals(a1, b, "不同 jar 路径应得到不同目录名");
    }

    @Test
    void workDirForReusesSameDirectory() throws Exception {
        Path root = Files.createDirectories(tempDir.resolve("brick-bootkit-executable"));
        String key = ExecutableMainLauncher.stableKey("/apps/demo-standalone.jar");
        Path first = ExecutableMainLauncher.workDirFor(root, key);
        Files.createFile(first.resolve("dep-a.jar"));
        Path second = ExecutableMainLauncher.workDirFor(root, key);
        assertTrue(first.equals(second), "重复运行应复用同一工作目录");
        assertTrue(Files.exists(second.resolve("dep-a.jar")));
    }

    @Test
    void prunesStaleLibraryJarsKeepingCurrentSet() throws Exception {
        Path work = Files.createDirectories(tempDir.resolve("work"));
        Files.createFile(work.resolve("dep-a.jar"));   // 当前依赖, 保留
        Files.createFile(work.resolve("dep-old.jar")); // 旧版本依赖, 删除
        Files.createFile(work.resolve("keep.txt"));    // 非 jar, 保留

        int removed = ExecutableMainLauncher.pruneStaleLibraryJars(work, Set.of("dep-a.jar"));

        assertEquals(1, removed);
        assertTrue(Files.exists(work.resolve("dep-a.jar")));
        assertFalse(Files.exists(work.resolve("dep-old.jar")));
        assertTrue(Files.exists(work.resolve("keep.txt")));
    }

    @Test
    void prunesExpiredWorkDirsButKeepsCurrentAndRecentAndForeign() throws Exception {
        Path root = Files.createDirectories(tempDir.resolve("brick-bootkit-executable"));
        String keepKey = "aaaaaaaaaaaaaaaa";
        String expiredKey = "bbbbbbbbbbbbbbbb";
        String recentKey = "cccccccccccccccc";
        Path keep = Files.createDirectories(root.resolve(keepKey));
        Path expired = Files.createDirectories(root.resolve(expiredKey));
        Path recent = Files.createDirectories(root.resolve(recentKey));
        Path foreign = Files.createDirectories(root.resolve("not-a-hex-dir"));
        Files.createFile(expired.resolve("old.jar"));

        long now = System.currentTimeMillis();
        Files.setLastModifiedTime(expired, FileTime.fromMillis(now - 48L * 60 * 60 * 1000));
        Files.setLastModifiedTime(recent, FileTime.fromMillis(now - 60 * 1000));
        Files.setLastModifiedTime(keep, FileTime.fromMillis(now - 48L * 60 * 60 * 1000));
        Files.setLastModifiedTime(foreign, FileTime.fromMillis(now - 48L * 60 * 60 * 1000));

        int removed = ExecutableMainLauncher.pruneStaleWorkDirs(root,
                ExecutableMainLauncher.DEFAULT_RETENTION_MILLIS, keepKey);

        assertEquals(1, removed, "只应删除过期且非当前使用的十六进制目录");
        assertTrue(Files.exists(keep), "当前使用的目录即使过期也必须保留");
        assertTrue(Files.exists(recent), "未过期的目录应保留");
        assertTrue(Files.exists(foreign), "非本入口命名规则的目录绝不触碰");
        assertFalse(Files.exists(expired), "过期目录应被清理");
    }
}
