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
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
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
 * {@code -cp}/{@code -classpath}/{@code -jar}/{@code -d}、ambient developmentMode）与命令行程序参数。</p>
 *
 * <p>临时空间：按主 jar 路径哈希分桶，<b>每次运行独占一个 run 目录</b>（并发安全，B6），并对该目录持有文件锁；
 * 下次启动按锁探活清理“进程已死但残留”的 run 目录（{@code kill -9} 泄漏自愈，B7）。根目录可用环境变量
 * {@code BRICK_EXEC_WORK_DIR} 覆盖，便于测试隔离。</p>
 *
 * @author brick-bootkit
 * @since 4.0.13
 */
public final class ExecutableMainLauncher {

    private static final String LIB_PREFIX = "lib/";
    private static final String LOCK_FILE_NAME = ".run.lock";
    static final String WORK_ROOT_ENV = "BRICK_EXEC_WORK_DIR";

    // 当前进程持有的锁（用于本进程存活标记，进程退出/被杀时由 OS 释放）
    private static FileChannel heldChannel;
    private static FileLock heldLock;
    private static Path currentRunDir;

    private ExecutableMainLauncher() {
    }

    public static void main(String[] args) throws Exception {
        URL location = ExecutableMainLauncher.class.getProtectionDomain().getCodeSource().getLocation();
        File jarFile = new File(location.toURI());
        String jarPath = jarFile.getAbsolutePath();

        Path bucket = workDirFor(workRoot(), stableKey(jarPath));
        Path runDir = acquireRunDir(bucket);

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
                Path target = runDir.resolve(fileName);
                Files.createDirectories(target.getParent());
                copyAtomically(jar.getInputStream(entry), target);
            }
        }

        String javaBinary = new File(new File(System.getProperty("java.home"), "bin"), "java").getAbsolutePath();
        List<String> command = buildCommand(javaBinary, jarPath, runDir.toString(),
                startClass.trim(), currentVmArguments(), args);

        ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
        // 强制独立(oneself)：剥离会改变模式的宿主环境, 避免 ambient developmentMode 串入子进程
        builder.environment().remove("PLUGIN_DEVELOPMENT_MODE");

        Process process = builder.start();
        final Process child = process;
        Thread shutdownHook = new Thread(() -> {
            try {
                child.destroy();
                if (!child.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                    child.destroyForcibly();
                }
            } catch (InterruptedException e) {
                child.destroyForcibly();
                Thread.currentThread().interrupt();
            } finally {
                cleanupRunDir();
            }
        });
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        int exitCode;
        try {
            exitCode = child.waitFor();
        } finally {
            cleanupRunDir();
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
     * 组装子进程启动命令：JVM 参数透传 + 独立 classpath（主 jar + 解出的 run 目录 lib/*） + Start-Class + 程序参数。
     */
    static List<String> buildCommand(String javaBinary, String jarPath, String runDir, String startClass,
                                     List<String> vmArgs, String[] programArgs) {
        String classpath = jarPath + File.pathSeparator + runDir + File.separator + "*";
        List<String> command = new ArrayList<>();
        command.add(javaBinary);
        // 标记子进程为“独立可执行包”模式：忽略 @OneselfConfig(developmentMode)，保证能起真实 Web 容器
        command.add("-D" + "brick.executable.standalone=true");
        if (vmArgs != null) {
            for (int i = 0; i < vmArgs.size(); i++) {
                String vmArg = vmArgs.get(i);
                if (isValueTakingClasspathArg(vmArg)) {
                    i++; // 跳过该选项的取值
                    continue;
                }
                if (isEmbeddedClasspathArg(vmArg) || isDevelopmentModeProp(vmArg)) {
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

    /** 取当前 JVM 的启动参数（不含程序参数），用于透传给子进程。 */
    static List<String> currentVmArguments() {
        try {
            return ManagementFactory.getRuntimeMXBean().getInputArguments();
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    /** 本入口专属临时根目录；可用环境变量 {@code BRICK_EXEC_WORK_DIR} 覆盖（测试隔离）。 */
    static Path workRoot() throws Exception {
        String override = System.getenv(WORK_ROOT_ENV);
        Path base = isBlank(override)
                ? Paths.get(System.getProperty("java.io.tmpdir"), "brick-bootkit-executable")
                : Paths.get(override);
        Files.createDirectories(base);
        return base;
    }

    /** 依据主 jar 绝对路径生成稳定的 16 进制分桶目录名。 */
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

    /** 主 jar 对应的分桶目录 {@code <workRoot>/<key>}。 */
    static Path workDirFor(Path workRoot, String key) throws Exception {
        Path dir = workRoot.resolve(key);
        Files.createDirectories(dir);
        return dir;
    }

    /**
     * 在分桶目录下创建一个本次运行独占的 run 目录并持有其文件锁；顺带清理同桶内“进程已死”的旧 run 目录。
     *
     * @return 本次运行的独占工作目录
     */
    static Path acquireRunDir(Path bucket) throws Exception {
        long pid = ProcessHandle.current().pid();
        String runId = pid + "-" + System.nanoTime();
        Path runDir = bucket.resolve(runId);
        Files.createDirectories(runDir);
        restrictOwnerOnly(runDir);
        // 先尽力清理已死的兄弟 run 目录（B7 泄漏自愈），失败忽略
        pruneDeadRunDirs(bucket, runDir);
        // 再持有本 run 目录锁（B6 存活标记）
        Path lockFile = runDir.resolve(LOCK_FILE_NAME);
        heldChannel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        heldLock = heldChannel.tryLock();
        currentRunDir = runDir;
        return runDir;
    }

    /**
     * 删除分桶内没有存活锁的 run 目录（进程已退出/被强杀的残留）。当前运行目录与仍持锁的目录保留。
     * 所有 IO/锁异常吞掉，不影响启动。
     *
     * @return 实际删除的目录数
     */
    static int pruneDeadRunDirs(Path bucket, Path keepRunDir) {
        if (bucket == null || !Files.isDirectory(bucket)) {
            return 0;
        }
        int removed = 0;
        try (Stream<Path> children = Files.list(bucket)) {
            List<Path> dirs = children.filter(Files::isDirectory).toList();
            for (Path dir : dirs) {
                if (dir.equals(keepRunDir)) {
                    continue;
                }
                if (!isLockedByAliveProcess(dir)) {
                    if (deleteRecursivelyQuietly(dir)) {
                        removed++;
                    }
                }
            }
        } catch (Exception ignored) {
            // 根目录不可读, 跳过清理
        }
        return removed;
    }

    /** 探测 run 目录是否被存活进程持锁；能拿到锁表示无人持有（已死）。 */
    static boolean isLockedByAliveProcess(Path runDir) {
        Path lockFile = runDir.resolve(LOCK_FILE_NAME);
        try {
            if (!Files.exists(lockFile)) {
                return false;
            }
            try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.WRITE)) {
                try (FileLock probe = channel.tryLock()) {
                    return probe == null; // 拿不到锁 => 仍被存活进程持有
                }
            }
        } catch (Exception e) {
            // 无法加锁/打开 => 保守认为存活, 不删除
            return true;
        }
    }

    private static void cleanupRunDir() {
        releaseLock();
        Path dir = currentRunDir;
        if (dir != null) {
            deleteRecursivelyQuietly(dir);
        }
    }

    /** 释放当前进程持有的锁（不删除目录）；测试与关停路径复用。 */
    static void releaseCurrentLock() {
        releaseLock();
    }

    private static void releaseLock() {
        try {
            if (heldLock != null) {
                heldLock.release();
            }
        } catch (Exception ignored) {
            // 忽略
        }
        try {
            if (heldChannel != null) {
                heldChannel.close();
            }
        } catch (Exception ignored) {
            // 忽略
        }
        heldLock = null;
        heldChannel = null;
    }

    private static boolean deleteRecursivelyQuietly(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted((a, b) -> b.getNameCount() - a.getNameCount())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                            // 忽略无法删除的项
                        }
                    });
            return !Files.exists(dir);
        } catch (Exception e) {
            return false;
        }
    }

    /** 尽力把 run 目录权限收紧为“仅属主 rwx”（POSIX）；非 POSIX 平台忽略。降低共享 TMP 下的篡改面。 */
    static void restrictOwnerOnly(Path dir) {
        try {
            Files.setPosixFilePermissions(dir,
                    java.util.EnumSet.of(java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                            java.nio.file.attribute.PosixFilePermission.OWNER_WRITE,
                            java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE));
        } catch (UnsupportedOperationException | IllegalArgumentException e) {
            // 非 POSIX 文件系统(如 Windows), 忽略
        } catch (Exception e) {
            // 权限收紧失败不影响启动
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

    /** 形如 {@code -cp <value>} / {@code -classpath <value>} / {@code -jar <value>} / {@code -d <value>}：连同取值剔除。 */
    private static boolean isValueTakingClasspathArg(String arg) {
        return "-cp".equals(arg) || "-classpath".equals(arg) || "-jar".equals(arg) || "-d".equals(arg);
    }

    /** 形如 {@code -cp=value} / {@code -classpath=value}：单 token 形式, 直接剔除。 */
    private static boolean isEmbeddedClasspathArg(String arg) {
        return arg.startsWith("-cp=") || arg.startsWith("-classpath=");
    }

    /**
     * 是否为 developmentMode 相关 {@code -D} 系统属性 token, 独立子进程需剔除以保证 oneself。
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

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
