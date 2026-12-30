# plugin-minimal

最小插件模板，用于快速生成一个可以被宿主加载的插件工程。

## 你需要改的地方

1. 把包名 `com.example.plugin` 改成你的插件包名
2. 修改 `pluginInfo.id`
3. 修改 `pluginInfo.bootstrapClass`
4. 修改插件版本和描述

## 打包

### 方式一：作为插件交给主应用加载（推荐生产形态）

```bash
mvn clean package
```

打包后把 `target/*-repackage.jar` 放到宿主的 `plugin.pluginPath` 指向目录，由主应用安装、启停和承载 Web 请求。

### 方式二：单插件独立生产运行

```bash
mvn -P standalone-prod clean package
java -jar target/brick-bootkit-plugin-minimal-1.0.0-SNAPSHOT-standalone.jar
```

该 profile 会：

- 将框架与 loader 依赖设为 `compile`，确保进入独立运行包；
- 以 `main` 模式 + `executableMain=true` 产出可执行 fat jar；
- 由轻量 launcher 解出内嵌依赖并以标准 `java -cp` 子进程调用插件 main；
- 插件以 oneself 模式启动，存在 Servlet 依赖时自动启动真实内嵌 Tomcat。

后台任务不希望启动 Web 容器时，可显式关闭：

```bash
java -Dplugin.standalone.web=NONE -jar target/brick-bootkit-plugin-minimal-1.0.0-SNAPSHOT-standalone.jar
```

独立运行时如需覆盖插件描述信息，可使用：

```bash
-Dplugin.standalone.id=my-plugin
-Dplugin.standalone.version=1.0.0
-Dplugin.standalone.bootstrapClass=com.example.plugin.TemplatePluginBootstrap
```
