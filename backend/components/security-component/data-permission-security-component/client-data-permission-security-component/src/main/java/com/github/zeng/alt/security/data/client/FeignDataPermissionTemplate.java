package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import org.springframework.util.StringUtils;

/**
 * 从管理端读取绑定当前身份的有效范围，供本地查询执行器使用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class FeignDataPermissionTemplate implements DataPermissionTemplate {
    private final DataPermissionFeignClient client;

    public FeignDataPermissionTemplate(DataPermissionFeignClient client) {
        this.client = client;
    }

    @Override
    public ResourceQuery resource(String resource) {
        return () -> resolve(resource);
    }

    private Either<String, DataPermissionQuery> resolve(String resource) {
        final String userId = UserContextHolder.getId();
        final String tenant = TenantContextHolder.getTenantId();
        if (!StringUtils.hasText(userId) || !StringUtils.hasText(tenant)) {
            return Either.left("数据权限查询需要当前租户和登录用户");
        }
        final var query = new DataPermissionQueryDto(tenant, resource, resource);
        return Try.of(() -> client.resolve(query.tenant(), query.resource(), query.permission()))
                .toEither("管理端数据权限查询失败")
                .flatMap(response -> Option.of(response)
                        .filter(RestResponse::isSuccess)
                        .flatMap(wrapper -> Option.of(wrapper.getData()))
                        .filter(result -> query.equals(result.query()))
                        .flatMap(result -> Option.of(result.scope()))
                        .filter(scope -> tenant.equals(scope.tenant()) && userId.equals(scope.userId()))
                        .toEither("管理端返回的数据范围与请求身份不匹配"));
    }
}
