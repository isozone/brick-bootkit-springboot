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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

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
 * <p>依赖解压目录按主 jar 绝对路径做稳定哈希命名并复用，避免每次运行都新建随机目录；进程被强杀
 * （{@code kill -9}）导致的残留会在下次启动时按过期策略（默认 24h）安全清理，且只作用于本入口专属目录。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public final class ExecutableMainLauncher {

    private static final String LIB_PREFIX = "lib/";
    static final String WORK_ROOT_NAME = "brick-bootkit-executable";
    static final long DEFAULT_RETENTION_MILLIS = 24L * 60L * 60L * 1000L;

    private ExecutableMainLauncher() {
    }

    public static void main(String[] args) throws Exception {
        URL location = ExecutableMainLauncher.class.getProtectionDomain().getCodeSource().getLocation();
        File jarFile = new File(location.toURI());
        String jarPath = jarFile.getAbsolutePath();

        Path workRoot = workRoot();
        String key = stableKey(jarPath);
        Path tempDir = workDirFor(workRoot, key);
        pruneStaleWorkDirs(workRoot, DEFAULT_RETENTION_MILLIS, key);

        String startClass;
        Set<String> extracted = new HashSet<>();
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
                copyAtomically(jar.getInputStream(entry), target);
                extracted.add(target.getFileName().toString());
            }
        }
        pruneStaleLibraryJars(tempDir, extracted);

        String javaBinary = new File(new File(System.getProperty("java.home"), "bin"), "java").getAbsolutePath();
        List<String> command = buildCommand(javaBinary, jarPath, tempDir.toString(),
                startClass.trim(), currentVmArguments(), args);

        ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
        // 强制独立(oneself)：剥离会改变模式的宿主环境/系统属性, 避免 ambient developmentMode 串入子进程
        builder.environment().remove("PLUGIN_DEVELOPMENT_MODE");
        Process process = builder.start();
        final Process child = process;
        Thread shutdownHook = new Thread(child::destroy);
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
                // 剥离 ambient developmentMode, 保证子进程走 oneself 独立模式
                if (isDevelopmentModeProp(vmArg)) {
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

    /** 本入口专属的临时根目录（{@code java.io.tmpdir/brick-bootkit-executable}）。 */
    static Path workRoot() throws Exception {
        Path root = Paths.get(System.getProperty("java.io.tmpdir"), WORK_ROOT_NAME);
        Files.createDirectories(root);
        return root;
    }

    /** 依据主 jar 绝对路径生成稳定的 16 进制目录名（同一 jar 复用同一目录）。 */
    static String stableKey(String jarPath) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(jarPath.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.substring(0, 16);
    }

    static Path workDirFor(Path workRoot, String key) throws Exception {
        Path dir = workRoot.resolve(key);
        Files.createDirectories(dir);
        return dir;
    }

    /**
     * 清理超过保留期且非当前使用的专属工作目录。仅作用于 {@code workRoot} 下形如本入口生成的目录，
     * 忽略一切 IO/权限异常，绝不抛出，避免影响启动。
     *
     * @return 实际删除的目录数
     */
    static int pruneStaleWorkDirs(Path workRoot, long retentionMillis, String keepKey) {
        if (workRoot == null || !Files.isDirectory(workRoot)) {
            return 0;
        }
        long threshold = System.currentTimeMillis() - retentionMillis;
        int removed = 0;
        try (Stream<Path> children = Files.list(workRoot)) {
            List<Path> dirs = children.filter(Files::isDirectory).toList();
            for (Path dir : dirs) {
                String name = dir.getFileName().toString();
                if (name.equals(keepKey) || !isHexKey(name)) {
                    continue;
                }
                try {
                    if (Files.getLastModifiedTime(dir).toMillis() < threshold) {
                        deleteRecursivelyQuietly(dir);
                        removed++;
                    }
                } catch (Exception ignored) {
                    // 目录可能被占用或无权限, 跳过
                }
            }
        } catch (Exception ignored) {
            // 根目录不可读, 跳过清理
        }
        return removed;
    }

    /**
     * 删除当前工作目录中不再属于本次依赖集合的旧 jar（例如升级后遗留的旧版本依赖）。忽略异常。
     *
     * @return 实际删除的文件数
     */
    static int pruneStaleLibraryJars(Path workDir, Set<String> keepFileNames) {
        if (workDir == null || !Files.isDirectory(workDir) || keepFileNames == null) {
            return 0;
        }
        int removed = 0;
        try (Stream<Path> files = Files.list(workDir)) {
            List<Path> candidates = files
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .filter(p -> !keepFileNames.contains(p.getFileName().toString()))
                    .toList();
            for (Path file : candidates) {
                try {
                    Files.deleteIfExists(file);
                    removed++;
                } catch (Exception ignored) {
                    // 文件可能被占用, 跳过
                }
            }
        } catch (Exception ignored) {
            // 目录不可读, 跳过清理
        }
        return removed;
    }

    private static void deleteRecursivelyQuietly(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted((a, b) -> b.getNameCount() - a.getNameCount())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                            // 忽略无法删除的项
                        }
                    });
        } catch (Exception ignored) {
            // 忽略遍历失败
        }
    }

    private static void copyAtomically(InputStream in, Path target) throws Exception {
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp-" + System.nanoTime());
        try (InputStream stream = in) {
            Files.copy(stream, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception atomicUnsupported) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean isHexKey(String name) {
        if (name.length() != 16) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) {
                return false;
            }
        }
        return true;
    }

    /** 形如 {@code -cp <value>} / {@code -classpath <value>} / {@code -jar <value>}：需连同其取值一起剔除。 */
    private static boolean isValueTakingClasspathArg(String arg) {
        return "-cp".equals(arg) || "-classpath".equals(arg) || "-jar".equals(arg);
    }

    /** 形如 {@code -cp=value} / {@code -classpath=value}：单 token 形式, 直接剔除。 */
    private static boolean isEmbeddedClasspathArg(String arg) {
        return arg.startsWith("-cp=") || arg.startsWith("-classpath=");
    }

    /**
     * 判断是否为 developmentMode 相关的 {@code -D} 系统属性 token, 独立子进程需剔除以保证 oneself。
     * 覆盖 {@code plugin.developmentMode} / {@code spring-boot3-brick-bootkit.developmentMode} / {@code developmentMode}。
     */
    static boolean isDevelopmentModeProp(String arg) {
        if (arg == null || !arg.startsWith("-D")) {
            return false;
        }
        String body = arg.substring(2);
        int eq = body.indexOf('=');
        String key = (eq >= 0 ? body.substring(0, eq) : body).trim();
        return "plugin.developmentMode".equals(key)
                || "spring-boot3-brick-bootkit.developmentMode".equals(key)
                || "developmentMode".equals(key);
    }
}
