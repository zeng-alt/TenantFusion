package com.github.zeng.alt.admin.domain.port.query;

/**
 * ABAC 工作台列表中的策略及其阶段内的执行位置。
 *
 * @param id 策略 ID
 * @param tenant 租户
 * @param permission 方法权限编码
 * @param condition 授权表达式
 * @param preAuth 是否为前置授权
 * @param executionOrder 从 1 开始的执行位置
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacWorkbenchPolicyVO(
        String id,
        String tenant,
        String permission,
        String condition,
        boolean preAuth,
        Integer executionOrder
) {
}
