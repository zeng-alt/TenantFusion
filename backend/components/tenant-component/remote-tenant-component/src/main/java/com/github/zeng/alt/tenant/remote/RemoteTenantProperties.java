package com.github.zeng.alt.tenant.remote;

import java.time.Duration;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 远程租户源配置：经 OpenFeign 从 admin 侧读取租户元数据。
 * <p>
 * 给没有租户库直连权限的应用（如 workflow）使用，与
 * {@code local-tenant-component} 提供同一对 SPI，有 local 时自动退让。
 * 端点保持鉴权（不进白名单），鉴权由 Feign 拦截器透传解决。
 * <p>
 * 超时走标准 Feign 配置：
 * {@code feign.client.config.tenant-admin-api.connectTimeout/readTimeout}。
 *
 * @author zengJiaJun
 * @since 2026年10月02日
 * @version 1.0
 */
@Data
@ConfigurationProperties(prefix = "alt.tenant.remote")
public class RemoteTenantProperties {

    /** 总开关，workflow 侧置 true 启用远程租户源 */
    private boolean enabled = false;

    /** 目标应用名，Feign 的 contextId 仍为 tenant-admin-api。 */
    private String serviceId = "admin-application";

    /** admin 服务基地址 */
    private String baseUrl = "http://127.0.0.1:8080";

    /** 租户元数据接口前缀，必须与 admin 侧 local 模块的 alt.tenant.store.path 对齐 */
    private String pathPrefix = "/v1/tenants";

    /**
     * 透传的租户头名，必须与 core 的 {@code alt.tenant.tenant-header} 对齐。
     */
    private String tenantHeader = "X-Tenant-Id";

    /** 单租户查询缓存有效期，admin 侧改租户后最迟延迟该时长可见 */
    private Duration cacheTtl = Duration.ofMinutes(10);
}
