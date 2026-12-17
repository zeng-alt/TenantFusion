package com.github.zeng.alt.security.abac.server.web;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQueryService;
import com.github.zeng.alt.security.abac.policy.AbacPolicySnapshotDto;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 策略查询端点，继续受宿主认证、授权及权威存储租户校验保护。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
public class AbacPolicyController {
    private final AbacPolicyQueryService queries;

    @GetMapping(AbacPolicyQueryService.PATH)
    public RestResponse<AbacPolicySnapshotDto> get(
            @RequestParam String tenant,
            @RequestParam String permission,
            HttpServletResponse response
    ) {
        return queries.get(new AbacPolicyQuery(tenant, permission)).fold(failure -> {
            final int status = "POLICY_SCOPE_MISMATCH".equals(failure.code()) || "TENANT_MISMATCH".equals(failure.code())
                    ? HttpServletResponse.SC_FORBIDDEN : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            response.setStatus(status);
            return RestResponse.<AbacPolicySnapshotDto>fail(failure.message()).code(status);
        }, RestResponse::success);
    }
}
