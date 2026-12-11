package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.port.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.AbacRoleGrantRepository;
import com.github.zeng.alt.admin.domain.port.AbacWorkbenchRepository;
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
        final var query = new AbacPolicyPageQuery("workflow", "user:update", false, " #91 ", 2, 10, null, null);
        when(access.requireTenant("abac:policies:read")).thenReturn("t001");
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
