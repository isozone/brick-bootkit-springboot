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
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
 * <p>子进程会透传本进程的 JVM 启动参数（如 {@code -D}/{@code -X}/{@code -javaagent}，但不含
 * {@code -cp}/{@code -classpath}/{@code -jar}）与命令行程序参数，使
 * {@code java -Dx=y -jar app.jar arg1} 的语义与常规 Spring Boot 可执行 jar 一致。</p>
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
        List<String> command = buildCommand(javaBinary, jarFile.getAbsolutePath(), tempDir.toString(),
                startClass.trim(), currentVmArguments(), args);

        Process process = new ProcessBuilder(command).inheritIO().start();
        final Process child = process;
        Thread shutdownHook = new Thread(() -> child.destroy());
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        int exitCode;
        try {
            exitCode = child.waitFor();
        } finally {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // 已进入关闭流程，无需移除
            }
        }
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /**
     * 组装子进程启动命令：JVM 参数透传 + 独立 classpath（主 jar + 解出的 lib/*） + Start-Class + 程序参数。
     *
     * @param javaBinary java 可执行文件绝对路径
     * @param jarPath    主 jar 绝对路径
     * @param libDir     解出的临时依赖目录
     * @param startClass 插件主类
     * @param vmArgs     需要透传的 JVM 参数（已过滤 -cp/-classpath/-jar）
     * @param programArgs 用户传入的程序参数
     * @return 可直接交给 ProcessBuilder 的命令数组
     */
    static List<String> buildCommand(String javaBinary, String jarPath, String libDir, String startClass,
                                     List<String> vmArgs, String[] programArgs) {
        String classpath = jarPath + File.pathSeparator + libDir + File.separator + "*";
        List<String> command = new ArrayList<>();
        command.add(javaBinary);
        if (vmArgs != null) {
            for (int i = 0; i < vmArgs.size(); i++) {
                String vmArg = vmArgs.get(i);
                // 透传本进程 JVM 参数, 但剔除会与新 classpath/入口冲突的选项及其取值
                if (isValueTakingClasspathArg(vmArg)) {
                    i++; // 跳过该选项的取值
                    continue;
                }
                if (isEmbeddedClasspathArg(vmArg)) {
                    continue;
                }
                command.add(vmArg);
            }
        }
        command.add("-cp");
        command.add(classpath);
        command.add(startClass);
        if (programArgs != null) {
            command.addAll(Arrays.asList(programArgs));
        }
        return command;
    }

    /**
     * 取当前 JVM 的启动参数（不含程序参数与 -jar/-cp），用于透传给子进程。
     * 单独抽取以便在无 JDK ManagementFactory 时也可回退。
     */
    static List<String> currentVmArguments() {
        try {
            return ManagementFactory.getRuntimeMXBean().getInputArguments();
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    /** 形如 {@code -cp <value>} / {@code -classpath <value>} / {@code -jar <value>}：需连同其取值一起剔除。 */
    private static boolean isValueTakingClasspathArg(String arg) {
        return "-cp".equals(arg) || "-classpath".equals(arg) || "-jar".equals(arg);
    }

    /** 形如 {@code -cp=value} / {@code -classpath=value}：单 token 形式, 直接剔除。 */
    private static boolean isEmbeddedClasspathArg(String arg) {
        return arg.startsWith("-cp=") || arg.startsWith("-classpath=");
    }
}
