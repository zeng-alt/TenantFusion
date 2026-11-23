package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantDataSourceResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅允许已认证的租户同步服务读取运行连接，普通用户和平台管理员均不能读取密码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("${alt.tenant.store.path:/v1/tenants}")
public class TenantConnectionEndpoint {
    private final ObjectProvider<TenantDataSourceResolver> resolvers;

    public TenantConnectionEndpoint(ObjectProvider<TenantDataSourceResolver> resolvers) {
        this.resolvers = resolvers;
    }

    @GetMapping("/connections/{key}")
    public ResponseEntity<TenantConnectionDto> get(@PathVariable String key) {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof ServiceCallAuthentication call)
                || call.getMode() != ServiceCallMode.SERVICE) {
            return ResponseEntity.status(403).build();
        }
        return resolvers.orderedStream().flatMap(resolver -> resolver.resolve(key).toJavaStream()).findFirst()
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
