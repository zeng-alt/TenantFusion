package com.github.zeng.alt.admin.domain.port;

import com.github.zeng.alt.security.abac.AbacFailure;
import io.vavr.control.Either;

/**
 * 保存当前租户下单个方法权限、单个授权阶段的策略执行顺序。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacPolicyOrderRepository {
    /** 返回是否实际发生移动。 */
    Either<AbacFailure, Boolean> move(String tenant, Long permissionId, boolean preAuth, Long policyId, int position);
}
