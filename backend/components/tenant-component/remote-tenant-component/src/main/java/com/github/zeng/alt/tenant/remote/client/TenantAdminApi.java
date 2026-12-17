package com.github.zeng.alt.tenant.remote.client;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantMetadata;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * admin 租户元数据端点的 Feign 声明（对端是
 * {@code local-tenant-component} 的 {@code TenantMetadataEndpoint}）。
 * <p>
 * 目标服务默认为 admin-application，contextId 为 tenant-admin-api；超时按标准键配置：
 * {@code spring.cloud.openfeign.client.config.tenant-admin-api.connectTimeout/readTimeout}。
 *
 * @author zengJiaJun
 * @since 2026年10月02日
 * @version 1.0
 */
@ServiceCall(mode = ServiceCallMode.SERVICE)
@FeignClient(
        name = "${alt.tenant.remote.service-id:admin-application}",
        contextId = "tenant-admin-api",
        url = "${alt.tenant.remote.base-url:http://127.0.0.1:8080}",
        path = "${alt.tenant.remote.path-prefix:/v1/tenants}",
        configuration = TenantFeignConfiguration.class)
public interface TenantAdminApi {

    @GetMapping("/connections/{key}")
    RestResponse<TenantConnectionDto> getConnection(@PathVariable("key") String key);

    /**
     * 单租户查询，缺席时对端返回 404。
     *
     * @param tenantId 租户标识
     * @return 元数据
     */
    @GetMapping("/{tenantId}")
    RestResponse<TenantMetadata> findById(@PathVariable("tenantId") String tenantId);

    /**
     * 全量启用租户，用于启动校验与预热。
     *
     * @return 元数据列表
     */
    @GetMapping
    List<TenantMetadata> findAll();
}
