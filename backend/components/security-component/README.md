# 密码登录与临时锁定

Admin 的 JWT、Cookie 密码登录和工作流的 Camunda 密码校验共用一条认证链。默认按用户服务返回的租户和用户名分别计数。

```yaml
security:
  username-login:
    enabled: true
    lockout:
      max-failures: 5
      duration: 15m
```

- 第 5 次连续输错密码时立即锁定。锁定期间正确密码也无法登录，重试不会延长锁定。
- 登录成功清除失败次数。触发锁定时也清除失败次数，到期后重新累计。
- 验证码错误、用户不存在、账号停用或自定义规则拒绝都不增加次数。临时锁定不撤销已签发的令牌或会话。
- `max-failures` 必须是正整数，`duration` 至少为 `1ms`。建议显式填写时间单位，例如 `30s`、`15m`、`1h`。

组件通过 `StorageTemplate` 保存状态。Admin 使用 Redis，多实例可以共享计数和锁定。未配置共享存储时，默认的 Guava 缓存仅在当前进程生效，失败计数自首次错误起保留一天，进程重启会清空本地状态。

## 自定义登录规则

在宿主应用的配置类中注册一个或多个 [PasswordLoginHandler](api-security-component/src/main/java/com/github/zeng/alt/security/api/PasswordLoginHandler.java) Bean。例如，临时暂停指定租户的密码登录。

```java
@Bean
@Order(10)
PasswordLoginHandler pauseTenantLogin() {
    return account -> "maintenance".equals(account.tenantId())
            ? Option.of(new DisabledException("该租户维护中，暂时无法登录"))
            : Option.none();
}
```

示例使用 `io.vavr.control.Option`、`org.springframework.core.annotation.Order` 和 `org.springframework.security.authentication.DisabledException`。

1. 账号通过基础状态检查后，组件按 `@Order` 从小到大调用各条规则的 `check`。参数只包含租户和用户名。
2. 返回 `Option.none()` 表示继续。首个返回认证异常的规则会中止登录，后续规则和密码比对都不会执行。
3. 自定义规则全部通过后，组件检查内置锁定状态，再由 Spring Security 校验密码。
4. 需要监听结果的规则可重写 `onBadCredentials` 和 `onSuccess`。前者仅在密码比对失败时调用，后者在密码认证成功时调用。内置计数与清零在自定义回调之后执行。

以上规则由 Servlet 默认密码认证提供者装配。接入自定义规则只需注册 Bean。自行替换 `AuthenticationProvider` 或 `AuthenticationManager` 的应用需要自行接入该链。
