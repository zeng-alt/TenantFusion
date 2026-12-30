# Render 免费演示环境

管理网页和 Admin 共用一个 Free Web Service，Workflow 使用第二个。只用管理端网址访问网页。两个服务分别使用 H2 文件库，共用同区域的免费 Key Value 校验会话。只要复用同一数据目录，进程重启可以继续读取原数据。Render 免费实例没有持久磁盘，休眠、实例重启或重新部署会清空数据和上传文件。缓存重启后需要重新登录。仅适合演示，请勿录入正式数据。

请在 master 租户中演示流程。独立库示例租户未建流程引擎表，Render 环境关闭跨租户的定时催办扫描，以免持续请求管理端。任务办理和即时通知继续使用原有接口。

## 数据目录

管理端在容器的 `/app/data` 目录保存 `admin.mv.db`、`tenant_store.mv.db`、`tenant_tdb.mv.db` 和租户数据源密钥。工作流在自己的 `/app/data` 目录保存 `workflow.mv.db`。演示账号只在初始化时设置密码。复用数据库时，修改环境变量不会重置已有密码。

## 部署

两个服务连接同一仓库的 `render-free` 分支。选择 Docker，Root Directory 和 Docker Command 留空，Dockerfile Path 填 `./Dockerfile`，Build Context 填 `.`，Health Check Path 填 `/healthz`。每个服务选一台 Free 实例，关闭 Auto-Deploy。先部署 Admin，再启动依赖它的 Workflow。

同区域创建一个 Free Key Value，保留禁止外部连接的默认设置。将下列环境变量放在同一个 Environment Group 中，关联到两个服务。随机密钥在可信环境生成，保存在 Render，勿提交到仓库。

| 共享变量 | 用途 |
| --- | --- |
| SPRING_DATA_REDIS_HOST | Key Value 的内部主机名，不含协议和端口，使用 6379 和库 0 |
| JWT_SECRET | 128 个随机字节的单行 Base64 |
| JWT_SECRET_REFRESH | 256 个随机字节的单行 Base64 |
| INTERNAL_SERVICE_CREDENTIAL | 64 个随机字节的十六进制字符串 |

| 独立变量 | 管理端 | 工作流 |
| --- | --- | --- |
| TF_SERVICE | admin（默认） | workflow |
| TF_PEER_HOST | Workflow 的公网主机名 | Admin 的公网主机名 |
| RENDER_ADMIN_PASSWORD | 用 Render 的 Generate 生成 | 不设置 |

`TF_SERVICE` 同时是 Docker 构建参数。切换它需要重新构建。`TF_PEER_HOST` 示例为 `tenantfusion.onrender.com`，不含协议或斜杠。Render 自动注入 `PORT`。Nginx 通过 HTTPS 转发跨服务请求并校验内部凭据，应用端口只在容器内监听。共享凭据应同时更新。

## 验证

访问两个服务的 `/healthz`，均应返回 `ok`。在 Admin 首页使用 `master` 租户的 `admin` 账号和上述密码登录，填写图形验证码。管理端的 `/admin/v1/` 和 `/camunda/v1/` 分别代理管理和工作流 API。直接访问 Workflow 的业务路径应返回 404。启动脚本只为演示库配置管理员密码，其他示例用户的默认密码已移除，开发环境不加载此配置。

本机可分别运行 `docker build -t tenantfusion-admin .` 和 `docker build --build-arg TF_SERVICE=workflow -t tenantfusion-workflow .` 检查构建。运行时需要上述环境变量、可访问的 Redis 和对端 HTTPS 域名。

两个实例共享工作区每月 750 小时免费时长。空闲 15 分钟后会休眠，第一次打开可能需要等待冷启动。构建分钟数和流量也由工作区共享。详见 [Render 免费方案](https://render.com/docs/free) 和 [Docker 构建参数](https://render.com/docs/docker)。
