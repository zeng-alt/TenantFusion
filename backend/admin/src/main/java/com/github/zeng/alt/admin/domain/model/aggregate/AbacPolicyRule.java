package com.github.zeng.alt.admin.domain.model.aggregate;

import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import io.vavr.control.Option;

/**
 * 单条 ABAC 策略的聚合根，维护表达式、授权阶段和执行位置。
 *
 * @param id 规则标识，新建入库前为空
 * @param tenant 所属租户
 * @param target 方法权限及执行阶段
 * @param condition 表达式，兼容历史策略缺失表达式的状态
 * @param executionOrder 执行位置，兼容历史策略尚未分配位置的状态
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPolicyRule(
    Option<Long> id,
    String tenant,
    AbacPolicyTarget target,
    Option<String> condition,
    Option<Integer> executionOrder
) {
    /** 新增策略追加到相应阶段已经分配的位置之后。 */
    public static AbacPolicyRule create(String tenant, AbacPolicyTarget target, String condition, int lastPosition) {
        return new AbacPolicyRule(Option.none(), tenant, target, Option.of(condition), Option.some(lastPosition + 1));
    }

    /** 编辑表达式时沿用原位置。 */
    public AbacPolicyRule changeCondition(String condition) {
        return new AbacPolicyRule(id, tenant, target, Option.of(condition), executionOrder);
    }

    /** 改变权限或阶段时将同一规则追加到目标队列。 */
    public AbacPolicyRule moveTo(AbacPolicyTarget target, String condition, int lastPosition) {
        return new AbacPolicyRule(id, tenant, target, Option.of(condition), Option.some(lastPosition + 1));
    }
}
