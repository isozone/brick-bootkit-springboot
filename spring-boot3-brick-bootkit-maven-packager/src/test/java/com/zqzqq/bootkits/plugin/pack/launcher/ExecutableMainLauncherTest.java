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

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutableMainLauncherTest {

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
}
