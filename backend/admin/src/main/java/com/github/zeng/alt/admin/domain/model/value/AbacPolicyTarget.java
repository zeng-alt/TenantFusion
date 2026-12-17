package com.github.zeng.alt.admin.domain.model.value;

/**
 * 策略绑定的方法权限及执行阶段。同一权限的前置和后置策略各自排序。
 *
 * @param permissionId 方法权限标识
 * @param permission 方法权限编码
 * @param preAuth 是否在方法执行前求值
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPolicyTarget(Long permissionId, String permission, boolean preAuth) {
}
