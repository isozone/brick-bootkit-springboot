# host-minimal

最小宿主模板，用于把插件框架快速接入一个标准 Spring Boot 3.x 项目。

## 你需要改的地方

1. 把包名 `com.example.host` 改成你的宿主项目包名
2. 按需修改 `artifactId`
3. 确认 `plugin.pluginPath` 指向你希望放插件包的目录

## 这个模板默认包含

- `spring-boot3-brick-bootkit-web`
- Web 管理台入口
- 最小 `application.yml`
- 标准 `@SpringBootApplication`

## 构建与启动

```bash
mvn clean package
java -jar target/brick-bootkit-host-minimal-1.0.0-SNAPSHOT-repackage.jar
```

主程序入口实现 `SpringBootstrap` 并通过 `SpringMainBootstrap` 启动，打包器会生成带 `ProdLauncher` 的主程序包。默认 `developmentMode=isolation`。

将插件 `*-repackage.jar` 放入 `plugin.pluginPath`（默认 `./plugins`）后重启主应用即可加载。生产环境请确保：

```yaml
plugin:
  runMode: prod
  pluginPath:
    - ./plugins
```

## 首次启动后建议执行

```text
GET /plugins-web/api/doctor
```

先看环境自检结果，再放入插件包。
