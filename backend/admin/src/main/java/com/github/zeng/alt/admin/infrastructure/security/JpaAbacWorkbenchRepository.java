package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.query.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchRepository;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.security.abac.method.AbacMethodResolver;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 工作台只在显式指定的当前租户内读取权限和策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaAbacWorkbenchRepository implements AbacWorkbenchRepository {
    private static final String PHASE = "coalesce(rule.preAuth, false)";
    private final PolicyRuleRepository policies;
    private final AbacPolicyMapper mapper;
    private final SecurityOperationCatalog catalog;
    private final AbacMethodResolver methods;

    @Override
    public List<SecurityOperationVO> listPermissions(String tenant) {
        return catalog.list(tenant, SecurityOperationKind.ABAC);
    }

    @Override
    public Page<AbacPermissionCatalogVO> pagePermissions(
            String tenant, String serviceId, String keyword, Pageable pageable
    ) {
        return catalog.pageAbacOperations(tenant, serviceId, keyword, pageable);
    }

    @Override
    public List<String> listPermissionServices(String tenant) {
        return catalog.listAbacOperationServices(tenant);
    }

    @Override
    public List<AbacPolicyDto> listPolicies(String tenant, String permission) {
        return policies.listByPermission(tenant, catalog.serviceId(), permission).stream()
                .map(this::toDto).toList();
    }

    @Override
    public Page<AbacWorkbenchPolicyVO> pagePolicies(
            String tenant, Long permissionId, Boolean preAuth, String keyword, Pageable pageable
    ) {
        final Sort sort = toPolicySort(pageable.getSort());
        final Pageable sortedPage = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort) : Pageable.unpaged(sort);
        return policies.pageWorkbench(tenant, permissionId, preAuth, keyword, sortedPage).map(rule -> {
            final AbacPolicyDto policy = toDto(rule);
            return new AbacWorkbenchPolicyVO(policy.id(), policy.tenant(), policy.permission(), policy.condition(),
                    policy.preAuth(), rule.getExecutionOrder());
        });
    }

    private Sort toPolicySort(Sort sort) {
        final Sort idDescending = Sort.by(Sort.Direction.DESC, "policyRuleId");
        return Option.ofOptional(sort.stream().findFirst()).map(order -> switch (order.getProperty()) {
            case "executionOrder" -> JpaSort.unsafe(Sort.Direction.DESC, PHASE)
                    .and(JpaSort.unsafe(order.getDirection(), "coalesce(rule.executionOrder, 2147483647)"))
                    .and(Sort.by("policyRuleId"));
            case "preAuth" -> JpaSort.unsafe(order.getDirection(), PHASE).and(idDescending);
            default -> Sort.by(order.getDirection(), "policyRuleId");
        }).getOrElse(idDescending);
    }

    @Override
    public Option<AbacPolicyDto> findPolicy(String tenant, Long permissionId, Long id) {
        return policies.findWorkbenchPolicy(tenant, permissionId, id).map(this::toDto);
    }

    private AbacPolicyDto toDto(PolicyRule rule) {
        return AbacPolicyDto.from(catalog.serviceId().equals(rule.getPermission().getServiceId())
                ? mapper.toCanonicalPolicy(rule, methods) : mapper.toPolicy(rule));
    }
}
