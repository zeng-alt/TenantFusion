# Workflow 原生构建与服务寻址

在目标操作系统和 CPU 架构上构建。Gradle 使用 JDK 21 编译项目，使用 GraalVM 25 生成原生程序。
升级 GraalVM 时同步核对 `gradle/libs.versions.toml` 中的 `graalvm-polyglot`，
嵌入式引擎的 Polyglot、GraalJS 和脚本引擎共用这个版本。

```sh
./gradlew :backend:workflow:nativeCompile
```

将 `backend/workflow/build/native/nativeCompile/` 整个目录一起部署，保留可执行文件旁的动态库。
先启动 Redis 和 Admin，等 Admin 可访问再启动 Workflow。引擎初始化时要从 Admin 读取租户元数据。

随应用部署的 BPMN、CMMN、DMN 文件放在 `backend/workflow/src/main/resources/processes/` 下。
引擎启动时只扫描该目录，包含子目录。通过 Workflow 接口在线发布流程不受此目录限制。

## 地址配置

| 环境变量 | 用途 | dev 默认值 | prod 默认值 |
| --- | --- | --- | --- |
| `ADMIN_BASE_URL` | Workflow 查询租户和流程身份 | `http://127.0.0.1:8080` | `http://admin-application:8080` |
| `DATA_PERMISSION_ADMIN_URL` | Workflow 查询数据权限 | 跟随 Admin | 跟随 Admin |
| `WORKFLOW_EVENT_URL` | Admin 查询 Workflow 事件 | `http://127.0.0.1:8081` | `http://workflow-application:8081` |
| `CONFIG_SERVER_URL` | Admin 启用远程配置源时的地址 | `http://127.0.0.1:8085` | `http://config-server:8085` |

原生程序启动时读取地址。生产环境给两个服务都设置 `SPRING_PROFILES_ACTIVE=prod`。
默认域名假设同一命名空间内的 Service 名称与应用名一致。跨命名空间、Service 端口不同或使用外部域名时，
覆盖表中的完整 URL，域名解析交给运行环境。例如 Service 对外提供 80 端口时可指定
`ADMIN_BASE_URL=http://admin-application.platform.svc.cluster.local:80`。

两个服务使用同一组 `JWT_SECRET`、`JWT_SECRET_REFRESH` 和 `INTERNAL_SERVICE_CREDENTIAL`。
由部署环境注入密钥，并配置各自的数据源和 Redis 连接。本地联调时两端也要提供相同的内部服务凭据。

## 验证

1. 检查 Workflow 日志里的远程租户源地址和多租户校验结果。
2. 用 Admin 登录后请求 `GET /v1/events/workflow/source`，核对 `serviceId` 为 `workflow-application`。
3. 向 Workflow 发布带脚本和人工任务的 BPMN，启动实例，核对脚本结果，办理任务后查询流程历史。
