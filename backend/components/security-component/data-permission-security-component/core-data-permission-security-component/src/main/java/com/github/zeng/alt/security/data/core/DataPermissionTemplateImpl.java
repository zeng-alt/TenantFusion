package com.github.zeng.alt.security.data.core;

import com.github.zeng.alt.security.data.spi.DataPermissionDepartmentResolver;
import com.github.zeng.alt.security.data.spi.DataPermissionPolicyLoader;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.security.data.scope.DataPermissionGrant;
import com.github.zeng.alt.security.data.scope.StandardDataPermissionScope;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.security.data.spi.DataPermissionSubjectResolver;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import io.vavr.control.Either;

import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 按授权并集合并范围；无规则产生空范围，错误不会变成全部数据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionTemplateImpl implements DataPermissionTemplate {
    private final DataPermissionSubjectResolver subjects;
    private final DataPermissionPolicyLoader policies;
    private final DataPermissionDepartmentResolver departments;
    private final DataPermissionProperties properties;
    private final DataPermissionScopeRegistry scopes;

    public DataPermissionTemplateImpl(
            DataPermissionSubjectResolver subjects,
            DataPermissionPolicyLoader policies,
            DataPermissionDepartmentResolver departments,
            DataPermissionProperties properties
    ) {
        this(subjects, policies, departments, properties, new DataPermissionScopeRegistry(Stream.empty()));
    }

    public DataPermissionTemplateImpl(
            DataPermissionSubjectResolver subjects,
            DataPermissionPolicyLoader policies,
            DataPermissionDepartmentResolver departments,
            DataPermissionProperties properties,
            DataPermissionScopeRegistry scopes
    ) {
        this.subjects = subjects;
        this.policies = policies;
        this.departments = departments;
        this.properties = properties;
        this.scopes = scopes;
    }

    @Override
    public ResourceQuery resource(String resource) {
        return permission -> () -> resolve(resource, permission, policies);
    }

    /** Reuse the range merger with a policy source scoped to the calling application. */
    public Either<String, DataPermissionQuery> resolve(
            String resource, String permission, DataPermissionPolicyLoader source
    ) {
        return subjects.resolve(permission).flatMap(subject ->
                source.list(resource, permission, subject).flatMap(rules -> resolve(subject, rules)));
    }

    private Either<String, DataPermissionQuery> resolve(DataPermissionSubject subject, List<DataPermissionRule> rules) {
        if ((subject.administrator() && properties.isAdministratorAll())
                || rules.stream().anyMatch(rule -> StandardDataPermissionScope.ALL.code().equals(rule.scope()))) {
            return Either.right(new DataPermissionQuery(subject.tenant(), subject.userId(), true, false, Set.of()));
        }
        return Either.sequenceRight(rules.stream().map(rule -> scopes.find(rule.scope())
                        .toEither("未注册的数据权限范围: " + rule.scope())
                        .flatMap(scope -> scope.resolve(subject, rule, departments))).toList())
                .map(grants -> merge(subject, grants.asJava()));
    }

    private DataPermissionQuery merge(DataPermissionSubject subject, List<DataPermissionGrant> grants) {
        if (grants.stream().anyMatch(DataPermissionGrant::all)) {
            return new DataPermissionQuery(subject.tenant(), subject.userId(), true, false, Set.of());
        }
        final Set<Long> departmentIds = new HashSet<>();
        final Map<String, Set<String>> valuesByColumn = new HashMap<>();
        for (DataPermissionGrant grant : grants) {
            departmentIds.addAll(grant.departmentIds());
            grant.valuesByColumn().forEach((code, values) -> {
                if (!values.isEmpty()) {
                    valuesByColumn.computeIfAbsent(code, key -> new HashSet<>()).addAll(values);
                }
            });
        }
        return new DataPermissionQuery(subject.tenant(), subject.userId(), false,
                grants.stream().anyMatch(DataPermissionGrant::self), departmentIds, valuesByColumn);
    }
}
