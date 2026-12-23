# 消息通知组件

业务模块仅引入 `api-notification-component`，构造器注入 `NotificationTemplate`。发送方和接收方分别选择实现，跨服务使用 Feign，不需要 MQ。

| 子模块 | 职责 | 接入位置 |
|---|---|---|
| `api-notification-component` | 消息模型、发送接口和自定义渠道 | 业务模块 |
| `remote-notification-component` | 使用 SERVICE 身份向 admin 投递 | 业务服务启动模块 |
| `server-notification-component` | 内部投递、用户收件箱和在线订阅 | 由存储模块传递引入 |
| `jpa-notification-component` | Spring Data JPA 和行级租户实体 | admin |
| `jdbc-notification-component` | JdbcClient 和显式租户条件 | 可替换 JPA |
| `sse-notification-component` | 服务端推送 | admin |
| `long-polling-notification-component` | HTTP 长轮询 | admin |

## 发送消息

```java
final var report = Notification.builder()
        .tenant("master")
        .recipient("alice")
        .category("report")
        .subject("月报已生成")
        .content("可前往报表中心下载")
        .referenceId("R-123")
        .targetPath("/reports/R-123")
        .dedupKey("R-123-ready")
        .persistent(true)
        .build();
notifications.send(report);

notifications.send(Notification.builder()
        .tenant("master")
        .recipient("alice")
        .category("progress")
        .subject("导出进度")
        .content("已完成 80%")
        .persistent(false)
        .build());
```

必填字段为租户、账号、类别和标题。正文为纯文本，业务标识和站内跳转路径由调用方提供。业务事务提交后才向 admin 发起请求，无事务时直接投递。

| 发送选项 | 存储和去重 | 前端行为 |
|---|---|---|
| `persistent(true)` 或省略 | 保存到收件箱。指定 `dedupKey` 时按租户、账号、类别和去重键查询已有记录 | 在线弹窗，同时刷新未读数和已打开的收件箱。离线后仍能查阅 |
| `persistent(false)` | 跳过消息存储和持久化事件发布，忽略去重键 | 在线弹窗，不增加未读数。离线或断线期间不补发 |

持久化消息可在弹窗点击「标为已读」，也可点击收件箱中的消息标记已读。提供 `targetPath` 时，两类消息的弹窗均可跳转到详情。关闭弹窗不会标记已读。首次连接或重连时只同步收件箱，不重复弹出历史消息。

远程地址由 `alt.notification.remote.base-url` 指定，服务名 `alt.notification.remote.service-id` 默认为 `admin-application`。两端沿用项目的 `feign.service.shared-credential`。内部投递端点只接受 SERVICE 身份，租户参数和消息租户必须一致。

## 存储与升级

JPA 和 JDBC 共用 `notification_message`，同时引入时优先 JPA。新宿主可在 Liquibase 清单引用 `db/notification/message.sql`。

admin 的业务库清单已包含升级脚本。升级会在每个业务库或租户 schema 内原地更名旧表，保留历史消息、已读状态和序列进度，补全旧消息的详情路径。独立的租户元数据库不存储消息。升级前请停止仍访问旧表的服务，并同步部署发送端、接收端和前端。分属不同数据库的历史数据需要另行迁移。

## 前端接入

前端代理前缀为 `/admin`，收件箱路径为 `/v1/notifications/inbox`。所有接口使用当前登录身份和租户。

| 方法 | 相对路径 | 功能 |
|---|---|---|
| GET | 根路径 | 按 `pageNo` 和 `pageSize` 分页 |
| GET | `/unread` | 未读数 |
| POST | `/{id}/read` | 标记已读 |
| GET | `/stream` | SSE 首次返回 `ready`，之后每个事件携带一条 JSON 消息 |
| GET | `/poll` | 返回下一条消息，超时时响应的 `data` 为空 |

在线消息通过 `NotificationPushVO` 提供标题、正文、类别、业务标识、站内路径和持久化标记。持久化消息的 `id` 为收件箱主键的十进制字符串，标记已读时直接使用原字符串。临时消息没有收件箱主键。自定义存储实现的 `NotificationStore.save` 需要返回生成的 `long` 主键。

两种通道均在订阅时固定租户和账号，在线消息只在当前 admin 实例内分发。前端优先使用 SSE，连接不可用时改用长轮询。

```yaml
alt:
  notification:
    sse:
      enabled: true
      timeout: 120s
    long-polling:
      enabled: true
      timeout: 25s
```

## 扩展

可通过 `NotificationChannel` Bean 和 `@Order` 增加有序投递渠道。持久化消息在保存后、提交前调用渠道，临时消息在事务提交后调用。前端推送扩展可订阅 `InboxChanges.subscribe(InboxRecipient.current())`，在连接关闭时释放订阅。替换存储时提供 `NotificationStore` Bean。
