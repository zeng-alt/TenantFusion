package com.github.zeng.alt.admin.domain.port.security;

import com.github.zeng.alt.security.abac.AbacFailure;
import io.vavr.control.Either;

/**
 * ABAC 策略维护所需的方法校验、归属校验和缓存操作。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacPolicyMaintenance {
    Either<AbacFailure, Boolean> validate(String permission, String condition, boolean preAuth);

    boolean exists(String tenant, Long permissionId, Long policyId);

    Either<AbacFailure, Boolean> refresh(String tenant, String permission);
}
