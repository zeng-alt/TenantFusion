package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface PolicyRuleRepository extends BaseRepository<PolicyRule, Long> {

    @Query("""
        select p from PolicyRule p
        join fetch p.permission permission
        where p.tenantBy = :tenant and permission.tenantBy = :tenant
          and permission.serviceId = :service and permission.code = :code and permission.enabled = true
        order by coalesce(p.executionOrder, 2147483647), p.policyRuleId
        """)
    List<PolicyRule> listByPermission(
            @Param("tenant") String tenant, @Param("service") String service, @Param("code") String code
    );

    @Query("""
            select rule from PolicyRule rule join fetch rule.permission permission
            where rule.policyRuleId = :id and rule.tenantBy = :tenant
              and permission.tenantBy = :tenant and permission.serviceId = :service
            """)
    Option<PolicyRule> findBusinessRule(Long id, String tenant, String service);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select permission from AbacPermissionResource permission
            where permission.tenantBy = :tenant and permission.permissionId in :permissionIds
            order by permission.permissionId
            """)
    List<AbacPermissionResource> lockOrdering(String tenant, Set<Long> permissionIds);

    @Query("""
            select coalesce(max(rule.executionOrder), 0) + 1 from PolicyRule rule
            where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
              and coalesce(rule.preAuth, false) = :preAuth
            """)
    int nextExecutionOrder(String tenant, Long permissionId, boolean preAuth);

    @Query("""
            select rule from PolicyRule rule
            where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
              and coalesce(rule.preAuth, false) = :preAuth
            order by coalesce(rule.executionOrder, 2147483647), rule.policyRuleId
            """)
    List<PolicyRule> listForOrdering(String tenant, Long permissionId, boolean preAuth);

    @Query(value = """
            select rule from PolicyRule rule join fetch rule.permission permission
            where rule.tenantBy = :tenant and permission.tenantBy = :tenant
              and permission.permissionId = :permissionId and permission.enabled = true
              and (:preAuth is null or coalesce(rule.preAuth, false) = :preAuth)
              and (:keyword = '' or locate(:keyword, lower(rule.condition)) > 0
                   or locate(:keyword, cast(rule.policyRuleId as String)) > 0)
            """, countQuery = """
            select count(rule) from PolicyRule rule join rule.permission permission
            where rule.tenantBy = :tenant and permission.tenantBy = :tenant
              and permission.permissionId = :permissionId and permission.enabled = true
              and (:preAuth is null or coalesce(rule.preAuth, false) = :preAuth)
              and (:keyword = '' or locate(:keyword, lower(rule.condition)) > 0
                   or locate(:keyword, cast(rule.policyRuleId as String)) > 0)
            """)
    Page<PolicyRule> pageWorkbench(String tenant, Long permissionId, Boolean preAuth, String keyword, Pageable pageable);

    @Query("""
            select rule from PolicyRule rule join fetch rule.permission permission
            where rule.policyRuleId = :id and rule.tenantBy = :tenant and permission.tenantBy = :tenant
              and permission.permissionId = :permissionId and permission.enabled = true
            """)
    Option<PolicyRule> findWorkbenchPolicy(String tenant, Long permissionId, Long id);
}
