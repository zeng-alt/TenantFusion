# 公共 Feign 服务调用组件

统一处理同一信任域内的出站调用、入站认证和用户上下文传递。服务名使用 `spring.application.name`，目标名使用 `@FeignClient.name`。

## 引入与配置

```kotlin
implementation(project(":backend:components:feign-component"))
```

所有参与调用的服务配置同一个共享凭据，各自保留自己的应用名：

```yaml
spring:
  application:
    name: workflow-application
feign:
  service:
    enabled: true
    shared-credential: ${INTERNAL_SERVICE_CREDENTIAL}
```

共享凭据同时用于出站发送和入站验证，不需要调用登记接口或维护调用方清单。
同一信任域内不再区分各服务的 scope 和资源范围；更换凭据时统一更新各服务的注入值并重启。
纯 SERVICE 认证直接读取配置，不依赖 Redis；USER 票据仍需要共享存储。

组件默认启用。`feign.service.enabled=false` 同时关闭入站认证适配和出站服务调用协议，
不再注入服务凭据或用户票据，也不移除原有认证头。接口仍由宿主安全链鉴权，不会自动放行。
启用时，仅处理标注 `@ServiceCall` 的 Feign 接口，未标注的外部客户端保持原有行为。

## Feign 类默认与方法覆盖

```java
@ServiceCall(mode = ServiceCallMode.SERVICE)
@FeignClient(name = "order-application", contextId = "orders")
public interface OrderFeignClient {
    @GetMapping("/internal/orders/status")
    ServiceStatusVO getStatus();

    @ServiceCall(mode = ServiceCallMode.USER)
    @GetMapping("/internal/orders/{id}")
    OrderVO getDetail(@PathVariable Long id);
}
```

在应用上用 `@EnableFeignClients(clients = OrderFeignClient.class)` 注册自己的接口。
组件自带的租户、ABAC、配置客户端自动注册。方法上的声明覆盖类上的声明。

`getStatus()` 使用 SERVICE，允许没有用户上下文的后台任务调用。
`getDetail()` 使用 USER，需要当前请求已经完成用户认证或携带有效内部票据，缺失时失败，不降级为 SERVICE。

Feign 的 name 必须使用目标应用名；同一应用的多个客户端用不同 contextId 区分。地址和超时通过标准 Feign 配置或服务发现设置：

```yaml
spring:
  cloud:
    openfeign:
      client:
        config:
          orders:
            url: http://order-host:8091
            connectTimeout: 3000
            readTimeout: 5000
```

## 接收接口与用户权限

```java
@RestController
@RequestMapping("/internal/orders")
@RequiredArgsConstructor
@ServiceCall(mode = ServiceCallMode.SERVICE)
public class OrderController {
    private final OrderService orders;

    @GetMapping("/status")
    public ServiceStatusVO getStatus() {
        return orders.getStatus();
    }

    @GetMapping("/{id}")
    @ServiceCall(mode = ServiceCallMode.USER)
    public OrderVO getDetail(@PathVariable Long id) {
        return orders.getDetail(id);
    }
}
```

接收端必须通过 Controller 注解、`feign.service.rules` 或 `ServiceCallRulesCustomizer` 声明允许的调用模式。
贡献者规则先应用，配置文件规则随后，Controller 注解最后，首次匹配生效。
声明规则只需要 HTTP 方法、路径和模式；代码 customizer 还可为 SERVICE 请求建立数据租户上下文。

SERVICE 只允许访问匹配 SERVICE 模式的接口，不能调用 USER 接口，也不会伪装成管理员。
USER 恢复真实用户身份，继续执行宿主的 RBAC、ABAC 和数据权限，管理接口继续检查平台管理员身份。

| 已有接口 | 模式 | 行为 |
| --- | --- | --- |
| `GET /v1/tenants`、`GET /v1/tenants/{tenantId}` | SERVICE | 读取租户路由元数据 |
| `GET /v1/tenants/connections/{key}` | SERVICE | 读取运行连接；普通用户不能读取连接口令 |
| `GET /internal/abac/policies` | SERVICE | 按查询租户建立上下文，权威存储继续校验数据租户 |
| `GET /internal/data-permissions/scope` | USER | 按用户票据解析数据范围，响应禁止缓存 |
| `PUT /internal/data-permissions/definitions` | SERVICE | 登记调用方的数据权限资源 |
| 配置 fetch 与 listener | SERVICE | 读取或监听应用配置 |
| `/api/config/admin/**` | USER | 真实用户仍须为平台管理员 |

单租户、租户连接、ABAC 策略和两个数据权限接口都使用 `RestResponse<T>`。客户端校验业务码后从 `data` 读取结果。租户列表 `GET /v1/tenants` 仍返回数组，单租户和连接缺失时仍返回 HTTP 404。升级这些内部接口时，Admin 和调用方需要同步更新。

配置客户端目标名默认 `admin-application`，用 `config.client.service-id` 调整，contextId 为 `businessConfig`。
租户客户端目标名也默认 `admin-application`，用 `alt.tenant.remote.service-id` 调整，contextId 为 `tenant-admin-api`。
ABAC 使用 `security.abac.client.service-id`，contextId 为 `abacPolicies`。

## USER 票据与共享存储

首次 JWT 认证成功后，JWT 过滤器在认证详情中记录 `VerifiedUserSession`，包含登录会话键和原访问令牌到期时间。
Feign 从已验证上下文自动签发短期随机票据。每一跳先验证共享凭据、目标应用名和接口模式，再解析用户票据。

票据默认 60 秒有效，不超过原访问令牌期限，可通过 `feign.service.ticket-ttl` 调整。
解析时继续检查原会话；注销、刷新替换或删除原会话后，票据不再有效。
下游转发已有票据不会扩展期限或改变用户与租户。

USER 恢复现有 `SecurityUser` 身份，业务继续使用 `UserContextHolder` 和 `TenantContextHolder`。
下游 JWT 过滤器识别已验证的内部身份后跳过 JWT 解码。请求结束恢复上下文，异步派发复用已验证身份。

USER 调用的参与服务须访问相同 Redis/逻辑库，并采用一致的票据和会话键前缀；本地或空存储不适用于跨进程票据。
共享密钥从应用配置读取，不保存在 Redis 凭据表中。

协议头自动写入：`X-Service-Client` 是源应用名，`X-Service-Key` 是共享凭据，`X-Service-Target` 是目标应用名，
`X-Service-Mode` 是模式；USER 额外携带 `X-Service-User-Ticket`。原用户 Authorization 不转发。

缺失或错误凭据、目标名不匹配、失效票据返回 401；接口或模式不允许返回 403。
