# 数据权限组件

## 单管理端与多个客户端

Admin 引入 `server-data-permission-security-component` 并启用 `security.data-permission.server.enabled=true`。
权限定义、角色授权和范围规则依旧由 Admin 的业务实现维护，分别使用 `main_permission`、`main_role_permission` 和
`main_data_permission`。服务端组件通过 `DataPermissionDefinitionStore` 和 `DataPermissionAuthority` SPI 调用宿主。

业务服务引入 `client-data-permission-security-component`。在使用 JPA 过滤的服务中，继续引入
`jpa-data-permission-security-component`，实体与方法的接入方式见下文。

```yaml
security:
  data-permission:
    client:
      source: remote
      service-id: admin-application
      # 开发直连使用 base-url，服务发现部署可省略。
      base-url: http://127.0.0.1:8080
```

客户端启动时收集 `@DataPermission`，AOT 构建生成同格式清单。客户端使用内部 SERVICE 身份发布完整清单，
Admin 按调用服务名和资源编码登记数据资源，移除的声明会停用。角色授权和范围规则在 Admin 的数据权限管理页配置。
通过管理端统一预置定义的部署可配置
`security.data-permission.client.publish-definitions=false`。

每次业务查询以内部 USER 票据读取当前用户的有效范围，服务端按租户和服务校验后计算部门与角色范围，
客户端在本地将范围应用到分页、计数和数据查询。内部调用参与方共用 Feign 服务凭据、票据和会话存储。
远程调用失败时拒绝该查询，客户端不缓存授权结果。

## 本地范围执行

通过实体字段注解和方法注解，把数据权限自动加入 Hibernate 生成的 SQL。普通 Repository 可以沿用现有查询接口。权限按租户、服务、资源和有效角色绑定，授权范围取并集，业务条件与租户条件始终取交集。已有 Querydsl Predicate / JPA Specification 门面继续支持显式范围过滤。

## 推荐接入：字段注解 + 方法开启

引入 `jpa-data-permission-security-component`。本地模式由宿主提供主体、规则和部门解析 SPI，远程模式使用 Admin 计算的范围。
实体通过 `@DataResource`、`@DataColumn` 和 `@TenantId` 声明资源与字段含义。方法拦截和链式查询共用这份映射。

```java
@Entity
@DataResource(value = "user", name = "用户")
public class User {
    @Id
    @DataColumn(DataColumnType.OWNER)
    private Long userId;

    @DataColumn(DataColumnType.DEPARTMENT)
    private Long deptId;

    @DataColumn(DataColumnType.TENANT)
    private String tenantBy;
}
```

也可直接识别已有 `@TenantId`，无需再添加 TENANT 注解。支持 `@MappedSuperclass` 继承和 JPA 属性访问，列名取 Hibernate 实际映射，包括 `@Column` 与命名策略。当前要求 tenant 为 String、owner 为 String/Long、department 为 Long，三种用途各声明一次；缺失、重复、错误类型、公式或跨表字段在启动时拒绝。

如果一个查询类只处理同一资源，可以在类上声明一次。

```java
@Component
@RequiredArgsConstructor
@DataPermission(resource = User.class)
public class UserQueries {
    private final UserRepository users;

    public Page<User> page(Pageable pageable) {
        return users.findAll(pageable);
    }

    public long count() {
        return users.count();
    }
}
```

注解可以标在类、接口方法或实现方法上，通过 Spring Bean 代理调用生效；同类自调用沿用 Spring AOP 的限制。组件在调用前解析一次权限并建立事务作用域，分页内容与 count 使用同一个范围快照。支持派生查询、JPQL/HQL、Specification 和 Querydsl；在数据库中先过滤，再分页。没有范围授权返回空结果，`ALL` 始终受租户条件约束。

组件在 Hibernate 构建 SQL AST 时，根据当前权限快照创建查询条件，授权值通过 JDBC 参数绑定。
方法退出或抛错都会恢复上下文。相同实体和相同范围的嵌套调用可复用作用域。同一实体嵌套切换到不同范围会明确拒绝，避免内层放宽外层权限。

### SQL 条件生成

`DataPermissionMappingContributor` 给受保护的实体和关联集合注册自动启用、适用于主键读取的 Filter 标记。
Hibernate 据此识别哪些加载计划受权限范围影响。`DataPermissionPersisterResolver` 在实体和集合各自的过滤位置消费标记，
交给 `DataPermissionPredicateBuilder` 构建 SQL AST。其他 Hibernate Filter 和软删除条件继续由 Hibernate 处理。

以用户表为例，以下仅列出数据权限组件贡献的条件。

| 有效范围 | 条件示例 |
|---|---|
| 仅本人 | `tenant_by = ? AND user_id = ?` |
| 单个部门 | `tenant_by = ? AND dept_id = ?` |
| 多个部门 | `tenant_by = ? AND dept_id IN (?, ?)` |
| 本人和部门 | `tenant_by = ? AND (user_id = ? OR dept_id = ?)` |
| 租户全部 | `tenant_by = ?` |
| 空范围 | `1=0` |

已有 `@TenantId` 的实体仍保留 Hibernate 自身的租户条件。只有多个有效范围需要取并集时才生成权限相关的 `OR`。

### 查询边界

- `@DataResource` 默认要求有效的权限作用域。逐个迁移查询的实体可声明 `requireScope = false`，此时仅在没有任何数据权限作用域时沿用原有访问控制。已有作用域内仍校验目标实体和有效范围。主体和规则加载由组件建立独立的内部读取边界。
- 主键查询启用 `applyToLoadByKey`，并在命中持久化上下文时复核缓存实体。若调用方已有事务中缓存了本次范围之外的受保护实体，会拒绝复用该上下文；不会通过 `clear()` 丢弃调用方状态。
- 数据权限作用域内，以及包含要求作用域的实体的持久化单元内，拒绝原生 SELECT，包括已缓存的执行计划。JdbcTemplate 不经过 Hibernate，不在注解覆盖范围内，禁止把它用作受保护数据的替代读取入口。
- 这是查询权限功能，不提供写授权。受保护方法中的即时批量写 SQL 会拒绝执行；不得用该注解替代修改、删除、审批等写操作的授权。流式结果必须在方法内消费，不能把未关闭的 Stream 返回到作用域外。
- 直接懒加载以受保护实体为元素的关联集合会拒绝，避免实体 Filter 未应用到集合加载 SQL。需要这些记录时，使用对应实体的已注解 Repository 查询方法；普通 Repository 返回 List 不受此限制。
- 受保护实体不允许二级实体缓存，包含受保护资源的持久化单元不允许 Hibernate 查询缓存，启用时在启动阶段拒绝。查询缓存键不包含从当前权限快照生成的 SQL AST 参数。
- 多表继承/secondary table 的字段映射暂不支持。保持原有租户 StatementInspector，组件的只读检查与其组合，不覆盖已有检查器。

## JOIN 查询

Repository 继续编写普通 JPQL、Specification 或 Querydsl JOIN。方法注解声明本次受保护的实体，Hibernate 根据实际表别名应用该实体的权限范围。例如 User 是受保护资源、Department 是辅助查询表时：

```java
@DataPermission(resource = User.class)
public Page<User> page(Pageable pageable) {
    return userRepository.pageWithDepartment(pageable);
}
```

```java
@Query(value = """
        select u from User u left join Department d
        on d.deptId = u.deptId and d.tenantBy = u.tenantBy
        """, countQuery = """
        select count(u) from User u left join Department d
        on d.deptId = u.deptId and d.tenantBy = u.tenantBy
        """)
Page<User> pageWithDepartment(Pageable pageable);
```

当前 JOIN 回归验证显式实体 JOIN、一对多关联 JOIN、关联标量投影、LEFT JOIN、非分页集合 FETCH JOIN、多对多目标表以及关联分页/count。组件在映射第二阶段给关联集合补上相同 Filter；只给实体注册 Filter 无法完整覆盖 `join folder.documents`。

LEFT JOIN 的右侧权限通过 JOIN 条件应用，右侧没有可见记录时保留左侧记录。过滤后的空关联不等于左侧资源无权访问；若业务要求必须存在可见右侧记录，使用 INNER JOIN 或 EXISTS。

一对多/多对多查询若以主实体为单位分页，需要匹配的 `select distinct root` 与 `count(distinct root.id)`，避免关联行导致重复和总数膨胀。不要用集合 FETCH JOIN 直接分页；先按权限分页主键，再批量查询关联数据。普通 JOIN 与受保护关联集合的直接懒加载是不同路径，后者仍明确拒绝。

当前每个 `@DataPermission` 仅声明一个实体。上面的例子没有为 Department 开启独立数据范围；如果 JOIN 两边都声明了 `@DataResource`，需要同时存在各自的权限作用域，不能用 User 的权限冒充 Department 的权限。目前尚未提供一个方法声明多资源的注解入口，也不支持直接重复 `@DataPermission`。

## 行为

- `SELF`：资源映射的 owner 字段等于可信当前用户 ID。
- `DEPT` 使用登录时从用户记录加载的部门。
- `DEPT_TREE`：当前租户有效部门树中的本部门和后代。
- `DEPT_SET`：规则关联的指定部门集合。
- `ALL`：当前租户全部数据；仍应用业务条件和软删除约束。
- 当前角色非空时只采用该角色；未选角色时合并仍属于用户的有效角色。Admin 按这些角色的业务范围规则过滤数据，HTTP 入口依其资源权限另行鉴权。
- 基础权限不足返回 403；有基础权限但没有范围规则时列表为空、详情按不存在处理。加载或 SQL 执行故障不会降级成全量查询。
- 方法上的 ABAC 授权独立生效。授予数据范围不会授予 HTTP 接口或 ABAC 方法权限。
- Admin 按租户、服务、资源和角色缓存规则。规则修改提交后，所有使用该资源的查询共享更新后的范围。

### 身份变更和自动续签

用户调部门、角色成员增删、角色启停或删除后，Admin 在事务提交后清除受影响用户在当前租户的访问令牌和角色缓存，保留刷新令牌。
下次请求携带有效刷新令牌时，Admin 重新加载角色和部门，原角色仍有效就保留选择，并通过 `X-New-Access-Token` 返回新令牌。
没有有效刷新令牌时需要重新登录。

账号启停、删除或登录名变更会同时撤销访问令牌和刷新令牌。事务回滚、重复提交相同角色或修改个人资料不会撤销会话。

只调整角色的接口权限、方法授权或数据范围时，更新相应的权限缓存。用户主动切换角色时，Admin 重新读取登录租户的用户身份并签发新令牌。

Workflow 的流程实例列表、详情和变量读取使用同一套租户和归属条件。范围外的实例与不存在的实例在详情和变量接口均返回 403。

## 角色与资源

租户创建并启用或重新启用后，Admin 从默认租户同步已登记的本地与远程权限定义。角色授权、策略和范围规则由各租户独立维护。

同一租户、同一服务内，每个角色对每个资源可配置一个范围。管理端按服务和资源展示目录，方法签名仅用于定位代码。
Admin 的 `JpaUserQueryRepository` 在类上声明 `@DataPermission(resource = User.class)`。用户列表、详情、卡片和高级搜索都使用 `user`。卡片仍单独校验 `@AbacAuthorize(permission = "user:info")`。
`User` 的 `userId` 和 `deptId` 分别表示归属用户和部门，租户列来自继承的 `@TenantId`。

保存、筛选数据范围使用 `resource`，原字段名 `permission` 仍可传入资源编码。规则响应保留 `permission` 字段，值为资源编码。例如部门主管角色的一条用户规则如下。

```json
{
  "serviceId": "admin-application",
  "resource": "user",
  "roleCode": "DEPT_MANAGER",
  "scope": "DEPT",
  "departmentIds": [],
  "enabled": true
}
```

### 从方法级规则升级

- Admin 和调用方需同步升级并重新生成 AOT 清单。把展示名称移到 `@DataResource`，移除 `@DataPermission` 的 `permission` 和 `name` 参数。手动查询改为 `dataPermission.resource("workflow-process-instance").get()`。
- 内部服务登记定义的 `code` 和查询的 `permission` 均使用资源编码。旧方法码不能再作为数据权限码。
- Liquibase V0032 按租户、服务、资源归并已登记的 DATA 定义，保留其余停用的旧定义。只有同一角色在每个入口都有有效授权，且范围和部门集合完全相同，才沿用启用状态。冲突或不完整的规则保留一条停用记录，管理员需在资源目录中核对范围后再启用。迁移不修改 HTTP 和 ABAC 授权。

列表保留 `username`、`gender`、`deptId`、`enabled`、`pageNo`、`pageSize`、`sort`、`order`。每页 1–100 条。高级搜索只允许 `userId`、`username`、`gender`、`deptId`、`enabled`，不开放 password、租户或关联实体字段。

`GET /v1/user/{id}` 返回 `RestResponse<UserDetailDto>`。用户不存在或不在可见范围内时，统一返回 HTTP 200，业务码为 `600`，提示“用户不存在”，不返回用户数据。缺少接口权限时仍返回 HTTP 403。用户卡片查询沿用原有的错误响应。

高级搜索请求示例（数字条件值采用 jpa-search-helper 的字符串格式）：

```json
{
  "filter": {
    "operator": "or",
    "filters": [
      {"operator": "eq", "key": "deptId", "value": "10"},
      {"operator": "contains", "key": "username", "value": "alice"}
    ]
  },
  "options": {"pageSize": 10, "pageOffset": 0}
}
```

`UserQueryService` 是业务读取入口；受保护的读路径不调用认证用 `UserRepository`。用户原 APT 列表、详情生成开关已关闭，删除路由及其他资源生成代码保持不变。新增读取、统计、批量或导出功能时，应通过同一权限门面执行，不能直接调用内部仓储或原生 SQL。

## 数据库升级与授权

H2、PostgreSQL 均新增 `V0022-2026-11-12-data-permission.sql`：创建 `main_data_permission` 和 `main_data_permission_department`，补充用户卡片、高级搜索权限；修正既有用户详情权限的正则转义，保留权限 ID 和角色关联。已有 RBAC 角色权限缓存需要通过现有失效接口刷新，或等待 TTL 到期。

新只读权限不会自动分配给普通角色；已有基础权限也不会自动得到全量数据范围。配置数据范围前，普通角色的用户查询返回空。宿主配置 `security.data-permission.administrator-all: true` 显式保留内置管理员的租户内全量查询，仍遵守 `security.context.admin.enabled`。

在「系统管理 → 数据权限管理」保存启用的规则时，Admin 同事务写入 `main_role_permission` 角色关系和
`main_data_permission` 范围规则，两者使用相同的 `permission_id`。查询时同时检查角色关系和范围规则。
`DEPT_SET` 的部门 ID 写入 `main_data_permission_department`。权限存储与查询由 Admin 实现组件 SPI。

从 V0033 起，撤销角色授权会直接删除 `main_role_permission` 记录，重新授权时新增记录。
Admin 的 `prod` 配置默认关闭 Liquibase。升级时先停止旧版写入，在各业务库执行迁移至 V0033，再启动新版。
迁移仅保留原先 `is_deleted = FALSE` 的授权并移除该列。跳过迁移会使旧库中已撤销的授权重新生效。

## 扩展和验证

API 模块以 `com.github.zeng.alt.security.data` 为根。查询入口 `DataPermissionTemplate` 位于根包，`annotation` 放实体和方法注解，`column` 定义字段语义，`scope` 定义范围策略，`model` 放规则、主体和查询快照，`spi` 放宿主加载接口，`remote` 和 `remote.dto` 放内部服务契约。

业务可以定义列编码，并注册实现 `DataPermissionScope` 的 Spring Bean。以仓库范围为例，在受保护实体声明字段：

```java
@DataColumn(WarehouseColumn.CODE)
private Long warehouseId;
```

```java
enum WarehouseColumn implements DataColumnType {
    WAREHOUSE;

    static final String CODE = "WAREHOUSE";

    @Override
    public String code() {
        return CODE;
    }
}
```

策略利用可信主体查询业务授权，返回该列允许值。下面的 `warehouseAccess` 是业务提供的查询服务：

```java
@Bean
DataPermissionScope warehouseScope(WarehouseAccessService warehouseAccess) {
    return new DataPermissionScope() {
        @Override
        public String code() {
            return "WAREHOUSE_ACCESS";
        }

        @Override
        public Either<String, DataPermissionGrant> resolve(
                DataPermissionSubject subject,
                DataPermissionRule rule,
                DataPermissionDepartmentResolver departments
        ) {
            return warehouseAccess.listIds(subject.tenant(), subject.userId())
                    .map(ids -> ids.stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet()))
                    .map(ids -> DataPermissionGrant.matching(WarehouseColumn.WAREHOUSE, ids));
        }
    };
}
```

- 范围编码使用大写字母开头，最多 64 个大写字母、数字或下划线。范围解析端拒绝重复注册编码，新增和编辑规则时校验是否已注册。原有五种编码继续可用。
- 自定义列支持单表中的 `String` 或 `Long` 字段，注解查询中单值使用等号，多值使用参数化 `IN`。多个范围或列条件取并集，最终仍与租户和业务查询条件取交集。工作流实例使用独立的查询执行器，已有映射支持本人和部门范围。
- 本地模式在业务应用注册策略；远程模式将业务提供的策略配置加入 Admin 的范围解析器所在应用，查询服务声明实际字段映射。跨服务传输解析后的允许值。
- 要在界面选择新范围，在 `data_permission_scope` 字典加上策略编码及显示名称。需要额外提交部门 ID 的自定义策略可通过接口维护，界面的指定部门控件对应内置 `DEPT_SET`。

Core 解析主体与合并范围，JPA 模块从 Hibernate 实体元数据注册权限映射。方法拦截和链式查询都在只读事务中使用同一套 SQL AST 过滤逻辑，一级缓存校验也复用已解析的列。

迁移旧配置时，将 `security.data-permission.resources` 或 `DataPermissionProperties.resource(...)` 中的资源编码移到实体的 `@DataResource` 上，将字段用途标到对应的属性上，然后删除手动注册。自定义列也直接使用注解。

```java
@DataColumn(WarehouseColumn.CODE)
private Long warehouseId;
```

使用 `DataPermissionJpaTemplate` 的方法可以标注 `@DataPermission(resource = User.class, applyFilter = false)` 登记资源，由链式查询负责开启过滤。每个构建器使用一种查询后端，每次终结操作重新授权，分页内容与 count 共用一次授权范围快照。

```java
return permissions.query(User.class)
        .where(businessPredicate)
        .page(pageable);
```

组件测试覆盖并集、空范围、配置绑定、AOT 元数据、分页/count/exists/详情、Specification 与 Querydsl。admin 测试覆盖 H2 迁移/回滚、可信主体角色交集和隔离 PostgreSQL/Redis 的真实 HTTP 查询。

```bash
./gradlew :backend:components:security-component:data-permission-security-component:core-data-permission-security-component:test \
  :backend:components:security-component:data-permission-security-component:jpa-data-permission-security-component:test
scripts/verify-security-docker.sh --tests '*Test'
```

既有用户查询适配验证记录：88 项测试通过（admin 73、Core 8、JPA 7），无失败或跳过；新增重点逻辑 JaCoCo 行覆盖率 87.5%–100%，workflow 编译通过。macOS ARM64 / GraalVM 21 quick-build 镜像构建成功，15 项用户查询原生检查通过；临时进程与测试容器已关闭，本机保留服务仍暂停。

用户认证和单条主体读取显式预取角色；分页在数据库中先完成，再批量加载结果用户的角色，避免集合 fetch join 退化为内存分页。用户卡片的部门名称通过标量查询加载。永久回归还在 `hibernate.bytecode.provider=none` 下执行用户查询，并检查分页包装与嵌套角色 DTO 的 AOT 绑定元数据。

额外探测到原生 `GET /v1/role` 在关联数据读取时仍会触发 Hibernate 运行时代理错误；该业务未接入本组件，本轮按范围保持代码不变。JVM 的角色列表回归用于确认本次未将用户数据范围应用到其他资源。

注解集成测试使用真实 H2、Hibernate 和普通 Spring Data Repository，断言实际集合结果、分页内容、count SQL、参数绑定、部门列表长度变化、跨租户隔离、无规则、异常清理、主键缓存、嵌套调用、受控策略读取及原生 SQL 拒绝。JPA 模块 `check` 已增加 80% 行覆盖率门槛：

```bash
./gradlew :backend:components:security-component:data-permission-security-component:core-data-permission-security-component:test \
  :backend:components:security-component:data-permission-security-component:jpa-data-permission-security-component:check
```

### AOT 和原生编译

`DataPermissionRuntimeHints` 注册 Hibernate 服务描述符、服务构造器，以及实体、一对多、多对多三种 Persister 的构造器。
SQL AST 适配使用了 Hibernate 7.4 的内部类型。升级 Hibernate 时需重新验证参数绑定、主键读取和关联查询，并用宿主应用验证原生构建。

```bash
./gradlew :backend:admin:compileAotJava :backend:admin:nativeCompile
```
