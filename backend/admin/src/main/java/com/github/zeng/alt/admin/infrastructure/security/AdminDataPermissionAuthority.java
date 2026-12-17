package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import com.github.zeng.alt.security.data.core.DataPermissionScopeRegistry;
import com.github.zeng.alt.security.data.core.DataPermissionTemplateImpl;
import com.github.zeng.alt.security.data.server.DataPermissionAuthority;
import io.vavr.control.Either;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin 通过真实用户和其有效角色计算服务查询的范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
public class AdminDataPermissionAuthority implements DataPermissionAuthority {
    private final DataPermissionTemplateImpl template;
    private final JpaDataPermissionPolicyLoader policies;

    public AdminDataPermissionAuthority(
            AdminDataPermissionSubjectResolver subjects, JpaDataPermissionPolicyLoader policies,
            JpaDataPermissionDepartmentResolver departments, DataPermissionProperties properties,
            DataPermissionScopeRegistry scopes
    ) {
        this.policies = policies;
        this.template = new DataPermissionTemplateImpl(subjects, policies, departments, properties, scopes);
    }

    @Override
    @Transactional(readOnly = true)
    public Either<String, DataPermissionQuery> resolve(String service, DataPermissionQueryDto query) {
        if (!query.resource().equals(query.permission())) {
            return Either.left("数据权限编码必须与资源编码一致");
        }
        return template.resolve(query.resource(),
                (resource, subject) -> policies.listForService(service, resource, subject));
    }
}
