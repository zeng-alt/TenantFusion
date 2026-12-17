package com.github.zeng.alt.admin.domain.port.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * 在租户边界内持久化 DATA 规则及校验其依赖的存储状态。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionRuleRepository {
    Option<DataPermissionRule> findById(String tenant, Long id);

    /** 在写入事务内锁定启用的数据资源，串行化相同权限下的规则查重。 */
    Option<DataPermissionRuleTarget> lockTarget(String tenant, @Nullable String serviceId, String resource, String roleCode);

    boolean existsOtherRule(String tenant, DataPermissionRuleTarget target, Option<Long> editingId);

    boolean containsEnabledDepartments(String tenant, Set<Long> departmentIds);

    DataPermissionRule save(DataPermissionRule rule);

    void delete(DataPermissionRule rule);
}
