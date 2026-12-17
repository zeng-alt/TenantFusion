package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.model.entity.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.repository.AbacRoleGrantRepository;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchRepository;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 工作台经领域端口读取当前租户的 ABAC 配置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacWorkbenchQueryServiceTest {
    private final AbacWorkbenchRepository repository = mock(AbacWorkbenchRepository.class);
    private final AbacRoleGrantRepository roles = mock(AbacRoleGrantRepository.class);
    private final AbacManagementAccess access = mock(AbacManagementAccess.class);
    private final AbacWorkbenchQueryServiceImpl queries = new AbacWorkbenchQueryServiceImpl(
            repository, roles, access, mock(AbacWorkbenchTemplate.class));

    @Test
    void onlyExposesPermissionsInTheCurrentTenant() {
        final var operation = new SecurityOperationVO("user:update", "更新用户", "", List.of(), false, "admin-application");
        when(access.requireTenant("abac:permissions:read")).thenReturn("t001");
        when(repository.listPermissions("t001")).thenReturn(List.of(operation));

        assertThat(queries.listPermissions()).containsExactly(operation);
    }

    @Test
    void resolvesPolicyPageUsingTheSelectedServiceAndCode() {
        final var query = new AbacPolicyPageQuery();
        query.setServiceId("workflow");
        query.setPermission("user:update");
        query.setPreAuth(false);
        query.setKeyword(" #91 ");
        query.setPageNo(2);
        query.setPageSize(10);
        when(access.requireTenant("abac:policies:page")).thenReturn("t001");
        when(access.requirePermissionId("workflow", "user:update")).thenReturn(54L);
        final var pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "id"));
        when(repository.pagePolicies("t001", 54L, false, "91", pageable)).thenReturn(Page.empty());

        assertThat(queries.pagePolicies(query)).isEmpty();
    }

    @Test
    void listsOnlyEnabledGrantedRoles() {
        when(access.requireRoleGrantTenant()).thenReturn("t001");
        when(access.requireLocalPermissionId("user:update")).thenReturn(54L);
        when(roles.listGrants("t001", 54L)).thenReturn(List.of(
                new AbacRoleGrant(5L, 7L, "AUDITOR", true),
                new AbacRoleGrant(8L, 9L, "USER", false)));

        assertThat(queries.listRoleGrants("user:update")).containsExactly("AUDITOR");
    }
}
