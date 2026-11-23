# 公共 Feign 服务调用组件

单个组件同时处理出站调用、入站认证和用户上下文传递。服务名使用 `spring.application.name`，目标名使用 `@FeignClient.name`。平台集中管理服务凭据及权限，业务服务不维护对端清单。

## 引入与本地配置

```kotlin
implementation(project(":backend:components:feign-component"))
```

每个服务只配置自己的凭据：

```yaml
spring:
  application:
    name: workflow-application
feign:
  service:
    credential: ${SERVICE_CREDENTIAL}
```

`SERVICE_CREDENTIAL` 是平台为该服务生成的独立凭据。服务之间不会共用同一个密钥，不需要为不同目标分别配密钥。应用若已经通过 JWT、租户、ABAC 或配置组件传递引入，无需重复声明依赖。

组件默认启用。`feign.service.enabled=false` 可关闭本应用的入站适配；出站协议只处理标注 `@ServiceCall` 的接口。组件不依赖 admin 或 JWT，不包含业务 Controller、ORM 或用户数据库。

## 平台登记一次服务身份

admin 提供 `/api/service-credentials`，所有管理操作继续要求真实用户属于平台租户并具有管理员权限。普通用户、租户管理员和 SERVICE 身份均不能管理凭据。

| 操作 | 请求 |
| --- | --- |
| 查看已登记服务，不返回凭据或摘要 | `GET /api/service-credentials` |
| 登记服务并生成一次性明文凭据 | `POST /api/service-credentials` |
| 更新启用状态、scope 和资源范围 | `PUT /api/service-credentials/{serviceId}` |
| 轮换凭据，旧凭据立即失效 | `POST /api/service-credentials/{serviceId}/rotate` |
| 删除服务身份 | `DELETE /api/service-credentials/{serviceId}` |

例如登记 workflow：

```bash
curl -X POST 'http://localhost:8080/api/service-credentials' \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "serviceId": "workflow-application",
    "scopes": ["tenant:read", "tenant:connections", "abac:read", "config:read"],
    "resources": {"tenants": ["master", "t001"], "apps": ["workflow"]}
  }'
```

响应沿用项目 `RestResponse`，`data` 包含 `serviceId` 与 `credential`。把返回的 `credential` 注入该服务的 `SERVICE_CREDENTIAL`；后续列表查询不能再次读取明文。`serviceId` 必须与该应用的 `spring.application.name` 一致。

更新授权或停用：

```json
{
  "enabled": false,
  "scopes": ["config:read"],
  "resources": {"apps": ["workflow"]}
}
```

每个新入站请求读取同一份平台记录，停用、删除或轮换后旧凭据不再被接受；已经受理的请求按其认证快照完成。轮换后更新该服务自身的凭据并重启或按现有配置机制刷新，无需修改其他服务。

平台管理路径也支持 USER 委托，调用服务须具有 `service-credentials:manage`，实际用户仍须通过平台管理员校验。

## Feign 类默认与方法覆盖

```java
@ServiceCall(mode = ServiceCallMode.SERVICE)
@FeignClient(name = "order-application", contextId = "orders")
public interface OrderFeignClient {
    @GetMapping("/internal/orders/status")
    ServiceStatusVO getStatus();

    @ServiceCall(mode = ServiceCallMode.USER)
    @GetMapping("/internal/orders/{id}")
    OrderVO getDetail(@PathVariable("id") Long id);
}
```

在应用上用 `@EnableFeignClients(clients = OrderFeignClient.class)` 注册自己的接口。组件自带的租户、ABAC、配置客户端自动注册。

`getStatus()` 继承 SERVICE，允许在没有用户上下文的后台任务中调用。`getDetail()` 覆盖为 USER，需要当前请求已经完成项目 JWT 认证或已携带有效的内部用户票据，缺失时失败，不降级为 SERVICE。

Feign 的 `name` 必须使用目标应用名；多个接口访问同一应用时用不同 `contextId` 区分。地址由标准 Feign URL 配置或服务发现提供，例如：

```yaml
spring:
  cloud:
    openfeign:
      client:
        config:
          orders: # 显式 contextId；未设置 contextId 时使用 name
            url: http://order-host:8091
            connectTimeout: 3000
            readTimeout: 5000
```

路由及地址配置属于 Feign 自身配置，不再额外维护 `targets`。公共 Capability 防止全局拦截器重新加入用户 JWT，未标注的外部 Feign 客户端保持原有行为。

## 接收接口与权限

```java
@RestController
@RequestMapping("/internal/orders")
@RequiredArgsConstructor
@ServiceCall(mode = ServiceCallMode.SERVICE, scope = "order:status")
public class OrderController {
    private final OrderService orders;

    @GetMapping("/status")
    public ServiceStatusVO getStatus() {
        return orders.getStatus();
    }

    @GetMapping("/{id}")
    @ServiceCall(mode = ServiceCallMode.USER, scope = "order:read")
    public OrderVO getDetail(@PathVariable Long id) {
        return orders.getDetail(id);
    }
}
```

方法声明整体覆盖类声明，接收方覆盖模式时同时填写该方法的 scope。scope 由服务端决定，不信任客户端自行提供的权限声明。

平台记录中的 `scopes` 只允许服务发起相应调用。USER 请求继续执行宿主的用户 RBAC、ABAC 和数据权限，管理接口继续检查平台管理员身份。SERVICE 只允许匹配其模式、scope 和资源边界的内部接口，不会伪装成管理员。

规则也可通过 `feign.service.rules` 或 `ServiceCallRulesCustomizer` 声明。贡献者规则先应用，配置文件规则随后，Controller 注解最后，首次匹配生效；所有规则都使用统一记录中的不可变 `ServiceCredentialDto` 校验资源范围。

| 已有接口 | 模式 / scope | 资源限制 |
| --- | --- | --- |
| `GET /v1/tenants`、`GET /v1/tenants/{tenantId}` | SERVICE / `tenant:read` | 全量路由元数据读取 |
| `GET /v1/tenants/connections/{key}` | SERVICE / `tenant:connections` | 独立的运行连接读取能力，普通用户不能读取连接口令 |
| `GET /internal/abac/policies` | SERVICE / `abac:read` | 查询租户与 `X-Tenant-Id` 相等，并位于 `resources.tenants` |
| 配置 fetch 与 listener | SERVICE / `config:read` | `appCode` 位于 `resources.apps` |
| `/api/config/admin/**` | USER / `config:manage` | 真实用户仍须为平台管理员 |

配置客户端目标应用名默认 `admin-application`，用 `config.client.service-id` 调整，`contextId` 为 `businessConfig`。租户客户端目标名也默认 `admin-application`，用 `alt.tenant.remote.service-id` 调整，`contextId` 为 `tenant-admin-api`。ABAC 使用已有的 `security.abac.client.service-id`，`contextId` 为 `abacPolicies`。

## USER 票据自动处理

首次 JWT 认证成功后，现有 JWT 过滤器在认证详情中记录 `VerifiedUserSession`，包含可撤销的登录会话键和原访问令牌到期时间。Feign 从这个已验证上下文自动签发短期随机票据，不需要配置 issuer。

票据属于平台服务信任域，不维护逐服务 audience 列表。每一跳先验证已登记的调用服务、目标应用名、接口模式、scope 和资源范围，然后才能解析用户票据。票据本身不能代替服务凭据或用户权限。

票据默认 60 秒有效，不超过原访问令牌期限。解析时继续检查原会话是否存在；注销、刷新替换或删除原会话后，后续解析失败。需要调整期限时可设置 `feign.service.ticket-ttl`。下游转发已有票据不会扩展其期限或更改用户与租户。

USER 模式恢复兼容现有 `SecurityUser` 的身份，业务仍使用 `UserContextHolder` 和 `TenantContextHolder`。下游 JWT 过滤器识别已经验证的 `ServiceCallAuthentication` 后跳过 JWT 解码。请求结束恢复上下文，长轮询异步派发复用本请求已验证的身份。

协议头由组件自动写入：`X-Service-Client` 为源应用名，`X-Service-Key` 为源服务自身凭据，`X-Service-Target` 为 Feign 目标名，`X-Service-Mode` 为模式；USER 额外带 `X-Service-User-Ticket`。原用户 Authorization 不转发。

## 共享存储

统一凭据通过 `StorageTemplate` 保存在共享 Redis Hash `feign:service-credentials`，只保存高熵随机凭据的 SHA-256 摘要、状态和授权。记录无 TTL，是平台身份数据，部署应启用 Redis 持久化与备份，并保护该键不被缓存淘汰。也可提供 `ServiceCredentialTemplate` Bean 替换默认存储。

平台独占凭据记录的写入权限，消费服务只读取。用户认证入口对票据命名空间有写权限，下游只读票据和原登录会话；通过 Redis ACL 或权威存储适配隔离这些权限。配置开关和 Java 接口不能替代存储访问控制。

所有服务必须访问相同 Redis/逻辑库并采用一致的键前缀策略。本地缓存或空存储不适用于跨进程认证。所有凭据和票据均通过 HTTPS 传递，不应进入日志或业务配置中心。

缺失或错误凭据、未登记或停用服务、失效票据返回 401；模式、scope、接口或资源越权返回 403，失败不会退回原用户 JWT 通道。

## 从旧配置迁移

移除 `feign.service.targets`、`clients`、`service-id`、`ticket.issuer` 和 `ticket.audiences`，不再读取它们。把旧账号的 scope/资源范围登记到平台，为每个服务注入自身生成的 `SERVICE_CREDENTIAL`。旧原始密钥不会自动导入或继续接受。

Feign name 改为实际目标应用名，原客户端别名保留为 contextId。原来的 `@ServiceCall`、方法覆盖及接收方资源约束继续使用。
