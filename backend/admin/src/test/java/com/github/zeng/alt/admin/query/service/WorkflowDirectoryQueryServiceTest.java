package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO.RoleVO;
import com.github.zeng.alt.admin.infrastructure.entity.Department;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 组织选择器使用当前租户、引擎用户名、角色编码和部门标识。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class WorkflowDirectoryQueryServiceTest {
    @Test
    void listsOnlyActiveDirectoryEntriesInCurrentTenant() {
        final var users = mock(UserRepository.class);
        final var roles = mock(RoleRepository.class);
        final var departments = mock(DepartmentRepository.class);
        final var service = new WorkflowDirectoryQueryServiceImpl(users, roles, departments);
        final var user = new User();
        user.setUsername("alice");
        user.setNickName("小王");
        final var deleted = new User();
        deleted.setDeleted(true);
        final var department = new Department();
        department.setDeptId(17L);
        department.setDeptName("研发部");
        when(users.findByTenantByAndEnabledTrueOrderByUsernameAsc("office")).thenReturn(List.of(user, deleted));
        when(departments.findByTenantByAndEnabledTrueOrderByDeptNameAsc("office")).thenReturn(List.of(department));
        when(roles.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc("office"))
                .thenReturn(List.of(new RoleVO("audit", "审核")));
        final var account = SecurityUser.withUsername("alice").id("101").tenant("office").roles(Set.of()).build();
        try {
            TenantContextHolder.switchTenant("office");
            UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(account, null, Set.of()));
            assertThat(service.list("users")).extracting("value").containsExactly("alice");
            assertThat(service.list("roles")).extracting("value").containsExactly("audit");
            assertThat(service.list("departments")).extracting("value").containsExactly("dept:17");
        } finally {
            TenantContextHolder.clear();
            UserContextHolder.clear();
        }
    }
}
