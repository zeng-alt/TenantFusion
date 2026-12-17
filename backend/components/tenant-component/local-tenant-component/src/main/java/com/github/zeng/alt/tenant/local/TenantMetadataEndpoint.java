package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.tenant.api.TenantMetadata;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 租户元数据 HTTP 端点：给 {@code remote-tenant-component} 远程读取。
 * <p>
 * 只返回启用中的租户（底层的 {@link TenantMetadataProvider} 已过滤停用/删除）。
 * 单租户查询用 {@link RestResponse} 包装，列表继续返回租户数组。
 *
 * @author zengJiaJun
 * @since 2026年10月02日
 * @version 1.0
 */
@RestController
@RequestMapping("${alt.tenant.store.path:/v1/tenants}")
public class TenantMetadataEndpoint {

    private final TenantMetadataProvider provider;

    public TenantMetadataEndpoint(TenantMetadataProvider provider) {
        this.provider = provider;
    }

    /**
     * 全量启用租户，供 remote 启动校验与预热。
     *
     * @return 元数据列表（可能为空）
     */
    @GetMapping
    public List<TenantMetadata> listAll() {
        return provider.findAll();
    }

    /**
     * 单租户查询，供 remote 路由解析。
     * <p>
     * 远程客户端根据 HTTP 404 区分租户不存在与服务错误。
     *
     * @param tenantId 租户标识
     * @param response HTTP 响应
     * @return 租户元数据或失败原因
     */
    @GetMapping("/{tenantId}")
    public RestResponse<TenantMetadata> getById(
            @PathVariable("tenantId") String tenantId,
            HttpServletResponse response
    ) {
        return provider.findById(tenantId)
                .map(RestResponse::success)
                .orElseGet(() -> {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    return RestResponse.<TenantMetadata>fail("租户不存在").code(HttpServletResponse.SC_NOT_FOUND);
                });
    }
}
