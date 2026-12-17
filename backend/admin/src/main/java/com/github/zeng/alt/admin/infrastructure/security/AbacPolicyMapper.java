package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.method.AbacMethodResolver;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * 映射 ABAC 领域规则、JPA 存储状态和执行快照。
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

    @Mapping(target = "id", source = "policyRuleId")
    @Mapping(target = "tenant", source = "tenantBy")
    @Mapping(target = "target", source = "entity")
    AbacPolicyRule toRule(PolicyRule entity);

    @Mapping(target = "permissionId", source = "permission.permissionId")
    @Mapping(target = "permission", source = "permission.code")
    @Mapping(target = "preAuth", expression = "java(Boolean.TRUE.equals(entity.getPreAuth()))")
    AbacPolicyTarget toTarget(PolicyRule entity);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "tenantBy", source = "tenant")
    @Mapping(target = "condition", source = "condition")
    @Mapping(target = "preAuth", source = "target.preAuth")
    @Mapping(target = "executionOrder", source = "executionOrder")
    void merge(AbacPolicyRule rule, @MappingTarget PolicyRule entity);

    default <T> Option<T> toOption(@Nullable T value) {
        return Option.of(value);
    }

    default <T> @Nullable T toColumn(Option<T> value) {
        return value.getOrNull();
    }
}
