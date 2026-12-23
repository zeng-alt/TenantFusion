package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.admin.query.api.WorkflowDirectoryQueryService;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 组织目录只暴露显示名和引擎标识，不返回用户实体。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class WorkflowDirectoryQueryServiceImpl implements WorkflowDirectoryQueryService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final DepartmentRepository departments;

    @Override
    @Transactional(readOnly = true)
    public List<Entry> list(String kind) {
        final String tenant = TenantContextHolder.getTenantId();
        if (!StringUtils.hasText(tenant) || !StringUtils.hasText(UserContextHolder.getUsername())) {
            throw new BaseException("请先登录并选择租户");
        }
        return switch (kind) {
            case "users" -> users.findByTenantByAndEnabledTrueOrderByUsernameAsc(tenant).stream()
                    .filter(user -> !Boolean.TRUE.equals(user.getDeleted())).map(this::entry).toList();
            case "roles" -> roles.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc(tenant).stream()
                    .map(role -> new Entry(role.name(), role.code())).toList();
            case "departments" -> departments.findByTenantByAndEnabledTrueOrderByDeptNameAsc(tenant).stream()
                    .filter(dept -> !Boolean.TRUE.equals(dept.getDeleted()))
                    .map(dept -> new Entry(dept.getDeptName(), "dept:" + dept.getDeptId())).toList();
            default -> throw new BaseException("未知目录类型");
        };
    }

    private Entry entry(User user) {
        final String username = user.getUsername();
        return new Entry(StringUtils.hasText(user.getNickName()) ? user.getNickName() + " (" + username + ")" : username,
                username);
    }
}
