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

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * 可执行 fat jar 的轻量入口。
 *
 * <p>标准 {@code java -jar} 不会加载主 jar 内嵌的 {@code lib/*.jar}。本入口把内嵌依赖解到临时目录，
 * 再以标准 {@code java -cp} 子进程调用 manifest 中 {@code Start-Class} 指定的插件 main 方法。
 * 插件随后以 oneself（独立）模式启动，可真实拉起内嵌 Servlet 容器。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public final class ExecutableMainLauncher {

    private static final String LIB_PREFIX = "lib/";

    private ExecutableMainLauncher() {
    }

    public static void main(String[] args) throws Exception {
        URL location = ExecutableMainLauncher.class.getProtectionDomain().getCodeSource().getLocation();
        File jarFile = new File(location.toURI());
        Path tempDir = Files.createTempDirectory("brick-bootkit-executable-");
        tempDir.toFile().deleteOnExit();

        String startClass;
        try (JarFile jar = new JarFile(jarFile)) {
            startClass = jar.getManifest().getMainAttributes().getValue("Start-Class");
            if (startClass == null || startClass.trim().isEmpty()) {
                throw new IllegalStateException("Missing Start-Class in executable jar manifest");
            }
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().startsWith(LIB_PREFIX) || !entry.getName().endsWith(".jar")) {
                    continue;
                }
                String fileName = entry.getName().substring(LIB_PREFIX.length());
                Path target = tempDir.resolve(fileName);
                Files.createDirectories(target.getParent());
                try (InputStream in = jar.getInputStream(entry)) {
                    Files.copy(in, target);
                }
                target.toFile().deleteOnExit();
            }
        }

        String javaBinary = new File(new File(System.getProperty("java.home"), "bin"), "java").getAbsolutePath();
        String classpath = jarFile.getAbsolutePath() + File.pathSeparator
                + tempDir.toString() + File.separator + "*";
        List<String> command = new ArrayList<>();
        command.add(javaBinary);
        command.add("-cp");
        command.add(classpath);
        command.add(startClass.trim());
        for (String arg : args) {
            command.add(arg);
        }

        Process process = new ProcessBuilder(command).inheritIO().start();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }
}
