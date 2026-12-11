package com.github.zeng.alt.security.data.scope;

import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.security.data.spi.DataPermissionDepartmentResolver;
import io.vavr.control.Either;

import java.util.Map;
import java.util.Set;

/**
 * 组件内置范围，编码与既有规则一致。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public enum StandardDataPermissionScope implements DataPermissionScope {
    SELF, DEPT, DEPT_TREE, DEPT_SET, ALL;

    @Override
    public String code() {
        return name();
    }

    @Override
    public boolean requiresDepartments() {
        return this == DEPT_SET;
    }

    @Override
    public Either<String, DataPermissionGrant> resolve(
            DataPermissionSubject subject, DataPermissionRule rule, DataPermissionDepartmentResolver departments
    ) {
        final Either<String, Set<Long>> departmentIds = switch (this) {
            case DEPT -> Either.right(subject.departmentId().map(Set::of).getOrElse(Set::of));
            case DEPT_TREE -> subject.departmentId().map(id -> departments.descendants(subject.tenant(), id))
                    .getOrElse(() -> Either.right(Set.of()));
            case DEPT_SET -> Either.right(rule.departmentIds());
            case SELF, ALL -> Either.right(Set.of());
        };
        return departmentIds.map(ids -> new DataPermissionGrant(this == ALL, this == SELF, ids, Map.of()));
    }
}
