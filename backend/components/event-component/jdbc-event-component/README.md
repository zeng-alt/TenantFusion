# JDBC 事件存储与管理

引入 `jdbc-event-component` 后启用 Modulith JDBC、Namastack JDBC、固定 schema 迁移和内部管理接口。
`api-event-component` 继续只提供发送、监听、上下文 API，不自动安装持久化。

## 接入服务

每个服务使用一个独立 schema，同一服务的多个实例共用该 schema。业务 JPA 不受影响；不要再同时引入
`spring-modulith-starter-jpa` 作为事件仓库。

```yaml
alt:
  event:
    store:
      schema: event_admin
      tenant-id: master
      table-prefix: ""
      migration-enabled: true
      migrate-legacy-tables: false

spring:
  modulith:
    events:
      completion-mode: archive
      externalization:
        mode: outbox
      jdbc:
        schema: ${alt.event.store.schema}
        schema-initialization:
          enabled: false

namastack:
  outbox:
    jdbc:
      schema-name: ${alt.event.store.schema}
      table-prefix: ${alt.event.store.table-prefix:}
      schema-initialization:
        enabled: false
```

schema 与前缀只有一个配置来源，框架原生配置引用它，启动时校验一致性。
当前 admin 为 `event_admin`，workflow 为 `event_workflow`。

Modulith 将已完成事件移入同一 schema 下的 `event_publication_archive`。管理列表、统计和详情同时读取活动表和归档表。
Namastack 的完成记录保存在 `outbox_record`。

同库 ROW / SCHEMA 租户使用限定 schema 的 SQL；发布仍参与业务事务，事件保留原租户与用户上下文。
schema 不会切换数据库。DATABASE 租户的独立连接无法通过这一配置访问主库事件表，固定主库与独立业务库
也不具有本地事务原子性；本组件不添加分布式事务或跨库自动双写。

## 迁移

`EventStorageMigration` 复用 `dataSource`，在专用 schema 内保存自己的 Liquibase 迁移历史，
先于事件仓库和 JPA 初始化执行，不替换宿主的业务 Liquibase。

admin 主 changelog 的 `EventLegacyChangeLogFilter` 排除三个历史事件 DDL，新租户不再创建事件表。
admin 首次迁移时的 `migrate-legacy-tables=true` 会把主数据源默认 schema 的旧 `event_publication`、`outbox_record`
记录迁入新表，保留编号、上下文、状态及次数，然后删除主库旧表和旧协调表。部署迁移时需先停止旧版实例，
确保没有旧实例继续向旧表写入。同一个迁移历史不会重复搬迁。

启用 `archive` 后，迁移会将服务 schema 中原有的 `COMPLETED` 发布记录搬入归档表。
若由部署系统执行迁移，请为启用归档的服务传入 changelog 参数 `archivePublications=true`。

历史租户独立 schema / 数据库里的旧表不自动扫描、合并或删除；有历史待处理记录时，应在切换前完成处理，
或核对所属服务后另行迁移。`migration-enabled=false` 时由部署系统执行 `db/event/changelog.yaml`；
不得开启框架自动建表代替这份迁移。

## 管理接口

- `GET /internal/events/source`：实际 schema 和表名。
- `POST /internal/events/search`：类型、原始状态、关键词、半开时间范围、页码和每页大小。
- `POST /internal/events/statistics`：相同筛选范围内的状态统计，不受选中的状态影响。
- `GET /internal/events/{kind}/{id}`：原始正文、上下文、错误与处理摘要。
- `POST /internal/events/{kind}/{id}/retry`：仅重试 FAILED 记录。

这些接口只接受公共 Feign SERVICE 身份。普通用户和匿名访问均被拒绝，接口不返回数据库地址或凭据。
列表查询不反序列化业务类型、不加载正文，数据库内执行筛选、稳定排序和分页。
分页复用 Spring Data 的 `PageRequest` / `Page`，接口返回统一的 `PageRestResponse`：
`data.pageData`、`data.total`、`data.pageNum`、`data.pageSize`，与用户管理一致。
前端复用 `MeCrud` / `MeQueryItem` 管理筛选、重置、分页和表格，不另维护页码与列表状态。
状态统计独立查询，不改变通用分页结构。
Modulith 的次数为完成尝试次数，Outbox 的次数为失败次数。

Modulith 重试调用 `FailedEventPublications`；Namastack 1.7.3 没有公开的单条重新入队接口，
使用原生失败查询、公开恢复工厂和仓库保存，保留原记录 ID、业务键、处理器与上下文，重置自动重试预算，
再由调度器处理。1.7.3 的失败查询会加载该服务的失败记录。

## 平台界面

入口：系统管理 → 事件管理（`/#/pms/event`），仅平台管理员可见和访问。
本地服务直接使用组件；远端服务通过以下配置接入，复用 `feign.service.shared-credential`：

```yaml
alt:
  event:
    management:
      sources:
        workflow:
          name: 工作流服务
          service-id: workflow-application
          base-url: http://127.0.0.1:8081
```

每次选择一个服务分页，远端不可用时显示错误，不返回假的空列表。管理重试先进入 master 管理事务，
事件真正执行时由原来的上下文适配器恢复业务租户。详情解析现有上下文显示原租户，未增加需要全表 JSON
扫描的租户分页筛选。各服务仍是各自记录的唯一处理者。
