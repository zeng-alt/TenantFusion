package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.security.data.spi.DataPermissionSubjectResolver;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 以当前租户、可信用户属性和有效角色解析行级数据范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class AdminDataPermissionSubjectResolver implements DataPermissionSubjectResolver {
    private final SecuritySubjectResolver subjects;

    @Override
    public Either<String, DataPermissionSubject> resolve(String resource) {
        return subjects.resolvePrincipal().map(subject -> {
            final var user = UserContextHolder.getSecurityUser();
            return new DataPermissionSubject(TenantContextHolder.getTenantId(), user.getId(),
                    subject.deptId(), Set.copyOf(subjects.selectedRoles(user)), subjects.hasAdmin(user));
        });
    }
}
