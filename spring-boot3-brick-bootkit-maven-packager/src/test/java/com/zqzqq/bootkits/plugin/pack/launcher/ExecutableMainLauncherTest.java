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
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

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
                "/tmp/run-123",
                "com.example.demo.DemoBootstrap",
                vmArgs,
                new String[]{"arg1", "arg2"});

        assertEquals("/opt/jdk/bin/java", command.get(0));
        assertTrue(command.contains("-Dbrick.executable.standalone=true"), "应标记子进程为独立可执行包");
        assertTrue(command.contains("-Dspring.profiles.active=prod"));
        assertTrue(command.contains("-Xmx256m"));
        assertTrue(command.contains("-javaagent:probe.jar"));
        assertFalse(command.contains("should-not-forward"));
        assertFalse(command.contains("should-not-forward-2"));
        assertFalse(command.contains("should-not-forward-3"));

        int cpIndex = command.indexOf("-cp");
        assertTrue(cpIndex > 0);
        String classpath = command.get(cpIndex + 1);
        assertTrue(classpath.contains("/tmp/app-standalone.jar"));
        assertTrue(classpath.contains(File.pathSeparator));
        assertTrue(classpath.contains("/tmp/run-123"));
        assertTrue(classpath.endsWith(File.separator + "*"));
        assertEquals("com.example.demo.DemoBootstrap", command.get(cpIndex + 2));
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
                "java", "/apps/a-standalone.jar", "/tmp/run", "com.x.Bootstrap",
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
    void concurrentRunsGetIsolatedDirsAndPruneDeadOnes() throws Exception {
        Path bucket = Files.createDirectories(tempDir.resolve("bucket"));

        Path runA = ExecutableMainLauncher.acquireRunDir(bucket);
        assertTrue(Files.isDirectory(runA), "应创建本次 run 目录");
        assertNotEquals(bucket, runA);
        assertTrue(ExecutableMainLauncher.isLockedByAliveProcess(runA), "本进程持锁 => 判定存活");

        // 模拟上一个被 kill -9 遗留、无主锁的 run 目录
        Path dead = Files.createDirectories(bucket.resolve("999999-dead"));
        Files.createFile(dead.resolve(".run.lock"));

        // 释放 runA 的锁后, 新一次运行应把 runA 与 dead 一并清理, 并保留自己的 runB
        ExecutableMainLauncher.releaseCurrentLock();
        Path runB = ExecutableMainLauncher.acquireRunDir(bucket);

        assertNotEquals(runA, runB, "每次运行使用独立 run 目录(B6)");
        assertFalse(Files.exists(dead), "无主旧 run 目录应被清理(B7)");
        assertFalse(Files.exists(runA), "已释放锁的目录应被视为可清理");
        assertTrue(Files.exists(runB), "当前 run 目录必须保留");

        ExecutableMainLauncher.releaseCurrentLock();
        deleteQuietly(runB);
        deleteQuietly(bucket);
    }

    @Test
    void keepsLiveSiblingsWhilePruning() throws Exception {
        Path bucket = Files.createDirectories(tempDir.resolve("bucket2"));
        Path mine = ExecutableMainLauncher.acquireRunDir(bucket);
        // mine 仍被本进程持锁, pruneDeadRunDirs(排除自身) 不应删除任何持锁目录
        Path other = Files.createDirectories(bucket.resolve("888888-alive"));
        Files.createFile(other.resolve(".run.lock"));
        // other 未持锁 => 会被清理; mine 是 keep 目标 => 保留
        int removed = ExecutableMainLauncher.pruneDeadRunDirs(bucket, mine);
        assertTrue(removed >= 1, "至少清理未持锁目录");
        assertTrue(Files.exists(mine));
        assertFalse(Files.exists(other));
        ExecutableMainLauncher.releaseCurrentLock();
        deleteQuietly(bucket);
    }

    private static void deleteQuietly(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> p = Files.walk(root)) {
            p.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(f -> {
                try {
                    Files.deleteIfExists(f);
                } catch (Exception ignored) {
                    // 测试清理, 忽略
                }
            });
        } catch (Exception ignored) {
            // 忽略
        }
    }
}
