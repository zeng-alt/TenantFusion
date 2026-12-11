package com.github.zeng.alt.security.data.scope;

import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.security.data.spi.DataPermissionDepartmentResolver;
import io.vavr.control.Either;

/**
 * 将一条已授权的规则解析为可下推的查询条件。业务通过 Spring Bean 提供实现。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionScope {
    String CODE_PATTERN = "[A-Z][A-Z0-9_]{0,63}";

    /** 返回用于保存规则的稳定编码。 */
    String code();

    /** 根据可信主体与授权规则计算可见范围。 */
    Either<String, DataPermissionGrant> resolve(
            DataPermissionSubject subject, DataPermissionRule rule, DataPermissionDepartmentResolver departments
    );

    /** 是否需要维护规则关联的部门 ID。 */
    default boolean requiresDepartments() {
        return false;
    }
}
