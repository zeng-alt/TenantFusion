# Render 免费演示环境

Admin 和管理网页共用一个 Free Web Service，Workflow 使用另一个。浏览器只访问管理端。两个服务通过公网 HTTPS 和共享内部凭据互访。数据库使用 Neon Free PostgreSQL，会话与验证码继续使用同区域的 Render Free Key Value。

## GitHub 构建和发布

[Render native images](../../.github/workflows/render-native.yml) 在 `render-free` 分支的相关源文件变更时运行。GitHub 托管的 Ubuntu 运行机用 GraalVM 编译 Linux x64 可执行程序，网页随管理端镜像一起发布。构建不读取线上数据库和 Render 的密钥。

1. 在两台运行机并行编译 Admin 和 Workflow。保留一天的 Actions 产物用于对照测试。
2. 在隔离环境启动临时 Redis 和启用 TLS 的 PostgreSQL 16。分别重启 JVM 和原生程序，验证四个数据库、验证码、登录、菜单、待办和业务列表。
3. 用 [Dockerfile.native](Dockerfile.native) 打包两个镜像，每个容器限制为 512 MiB，再次验证网页、健康检查、登录和跨服务调用。测试环境在本机回环地址模拟 Render 服务间的 HTTPS 入口，线上始终验证对端 TLS 证书。
4. 验证通过后由工作流自带的 `GITHUB_TOKEN` 推送到 GHCR。每次发布保留完整提交 SHA 和 `render-free` 两个标签。部署建议固定 SHA，两项服务选用同一次构建。新包默认为私有，Render 可用只读的包凭据拉取。公开包可匿名拉取，公开后无法恢复私有。

| 服务 | 镜像地址 | PostgreSQL 数据库 |
| --- | --- | --- |
| Admin + Web | `ghcr.io/zeng-alt/tenantfusion-admin:<SHA>` | `tf_admin`、`tf_tenants`、`tf_demo` |
| Workflow | `ghcr.io/zeng-alt/tenantfusion-workflow:<SHA>` | `tf_workflow` |

## 数据库

在同区域的 Neon 免费项目内创建两组独立登录角色。管理端角色拥有业务主库、租户目录和独立租户演示库。工作流角色只需拥有工作流库。为各库的所有者保留建表、建 schema 和迁移权限。使用直连端点，连接参数由 [postgres.yml](postgres.yml) 和 [postgres-admin.yml](postgres-admin.yml) 生成，客户端使用系统 CA 验证证书和主机名。数据库密码独立传递，避免拼入 URL。演示登录使用 `master`，独立库示例租户没有初始化流程引擎表。

初次启动按现有迁移脚本初始化空库。只为未初始化的演示管理员写入密码哈希。修改 `RENDER_ADMIN_PASSWORD` 不会覆盖数据库里的现有密码。保留并独立备份租户数据源加密密钥，重建实例时仍使用原密钥。附件和头像如果写在实例本地，休眠后仍会丢失。

## Render 配置

在每个服务的 Settings → Build → Source 中选择对应的现有镜像。保留 Free 实例、区域、域名、环境变量组和 `/healthz` 健康检查。使用镜像内置启动命令。更新配置时先保存未部署的变量，再切换镜像。Admin 健康后再部署 Workflow。更新 GHCR 标签不会自动重启 Render，使用新 SHA 更新镜像来源或在固定标签上手动部署。

同区域创建一个 Free Key Value，保留禁止外部连接的默认设置。将下列环境变量放在同一个 Environment Group 中，关联到两个服务。随机密钥在可信环境生成，保存在 Render，勿提交到仓库。

| 共享变量 | 用途 |
| --- | --- |
| TF_PG_HOST | Neon 直连端点域名，不带协议、用户名、库名或参数 |
| SPRING_DATA_REDIS_HOST | Key Value 的内部主机名，不含协议和端口，使用 6379 和库 0 |
| JWT_SECRET | 128 个随机字节的单行 Base64 |
| JWT_SECRET_REFRESH | 256 个随机字节的单行 Base64 |
| INTERNAL_SERVICE_CREDENTIAL | 64 个随机字节的十六进制字符串 |

| 独立变量 | 管理端 | 工作流 |
| --- | --- | --- |
| TF_SERVICE | admin | workflow |
| TF_PG_USER | 管理端角色 | 工作流角色 |
| TF_PG_PASSWORD | 管理端角色密码 | 工作流角色密码 |
| TF_TENANT_KEY | 32 个随机字节的单行 Base64，首次生成后固定保存 | 不设置 |
| TF_PEER_HOST | Workflow 的公网主机名 | Admin 的公网主机名 |
| RENDER_ADMIN_PASSWORD | 用 Render 的 Generate 生成 | 不设置 |

`TF_SERVICE` 已经写入镜像。已有的 Render 同名变量需要与镜像一致。`TF_PEER_HOST` 示例为 `tenantfusion.onrender.com`，不含协议或斜杠。Render 自动注入 `PORT`。Nginx 通过 HTTPS 转发跨服务请求并校验内部凭据，应用端口只在容器内监听。共享凭据应同时更新。

## 验证

访问两个服务的 `/healthz`，均应返回 `ok`。在 Admin 首页使用 `master` 租户的 `admin` 账号和上述密码登录，填写图形验证码。管理端的 `/admin/v1/` 和 `/camunda/v1/` 分别代理管理和工作流 API。直接访问 Workflow 的业务路径应返回 404。启动脚本只为演示库配置管理员密码，其他示例用户的默认密码已移除，开发环境不加载此配置。

## 数据保护和回退

上线前先确认旧演示数据是否需要保留。原 H2 数据不会自动导入 PostgreSQL，替换旧实例后其临时文件和内存数据无法恢复。PostgreSQL 上线后备份四个数据库和密钥。回退使用上一个兼容的 GHCR 提交标签，保留相同的连接变量。涉及不兼容迁移时需配合数据库备份恢复。

根目录 `Dockerfile` 保留 JVM 和文件版 H2 的本地演示方式。原生镜像要求 PostgreSQL，缺少连接参数会停止启动。H2 的 `admin.mv.db`、`tenant_store.mv.db`、`tenant_tdb.mv.db` 和 `workflow.mv.db` 仅在数据目录保留时可复用。Render Free 的临时文件系统不适合存放这些文件。

## 免费额度

两个实例共享每月 750 实例小时，空闲 15 分钟会休眠。保留自动休眠，不配外部保活任务。Neon Free 项目共享 1 GB 数据库存储、每月 100 CU 小时和 5 GB 公网传输。免费额度不保证全天在线，数据库或实例耗尽额度后可能暂停。请关注计算和流量用量。

[Render 免费方案](https://render.com/docs/free) · [Render 镜像部署](https://render.com/docs/deploying-an-image) · [Neon 额度](https://neon.com/docs/introduction/plans) · [GHCR 计费](https://docs.github.com/en/billing/concepts/product-billing/github-packages)
