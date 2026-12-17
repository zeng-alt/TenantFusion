package com.github.zeng.alt.admin.domain.port.repository;

import com.github.zeng.alt.admin.domain.model.value.AbacPolicyOrder;
import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import io.vavr.control.Option;

import java.util.Map;
import java.util.Set;

/**
 * 本地方法策略的写入仓储，在当前租户和事务内访问策略与执行顺序。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacPolicyRuleRepository {
    Option<AbacPolicyRule> findById(String tenant, Long id);

    Option<AbacPolicyTarget> findTarget(String permission, boolean preAuth);

    /** 在写入事务中按权限标识顺序加锁。 */
    void lock(String tenant, Set<Long> permissionIds);

    int lastPosition(String tenant, AbacPolicyTarget target);

    AbacPolicyOrder listOrder(String tenant, Long permissionId, boolean preAuth);

    /** 持久化同一事务内已加载的策略的位置。 */
    void savePositions(Map<Long, Integer> positions);

    AbacPolicyRule save(AbacPolicyRule rule);

    void delete(AbacPolicyRule rule);
}
