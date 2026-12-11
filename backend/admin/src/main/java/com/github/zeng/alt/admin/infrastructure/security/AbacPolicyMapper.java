package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.method.AbacMethodResolver;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * 将持久化规则映射为 ABAC 组件使用的策略快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface AbacPolicyMapper {
    @Mapping(
            target = "id",
            source = "policyRuleId"
    )
    @Mapping(
            target = "tenant",
            source = "tenantBy"
    )
    @Mapping(
            target = "permission",
            source = "permission.code"
    )
    @Mapping(
            target = "preAuth",
            expression = "java(Boolean.TRUE.equals(rule.getPreAuth()))"
    )
    AbacPolicy toPolicy(PolicyRule rule);

    /** 将当前服务已有策略中的历史参数引用转成位置变量。 */
    default AbacPolicy toCanonicalPolicy(PolicyRule rule, AbacMethodResolver methods) {
        final var policy = toPolicy(rule);
        if (policy.condition() == null) {
            return policy;
        }
        return new AbacPolicy(policy.id(), policy.tenant(), policy.permission(),
                methods.canonicalCondition(policy.permission(), policy.condition()), policy.preAuth());
    }

    /**
     * 主键由存储生成，租户由调用方按认证上下文设置。
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    @Mapping(
            target = "policyRuleId",
            ignore = true
    )
    @Mapping(
            target = "tenantBy",
            ignore = true
    )
    @Mapping(
            target = "permission",
            ignore = true
    )
    @Mapping(target = "executionOrder", ignore = true)
    PolicyRule toEntity(AbacPolicyCreateCmd cmd);

    /**
     * 更新条件、授权阶段和业务权限，保留规则主键及租户。
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    @Mapping(
            target = "policyRuleId",
            ignore = true
    )
    @Mapping(
            target = "tenantBy",
            ignore = true
    )
    @Mapping(
            target = "permission",
            ignore = true
    )
    @Mapping(target = "executionOrder", ignore = true)
    void merge(AbacPolicy policy, @MappingTarget PolicyRule rule);
}
