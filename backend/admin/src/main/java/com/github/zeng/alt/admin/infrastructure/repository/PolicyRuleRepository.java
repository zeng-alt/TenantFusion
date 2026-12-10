package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PolicyRuleRepository extends BaseRepository<PolicyRule, Long> {

    @Query("""
        select p from PolicyRule p
        join fetch p.permission permission
        where p.tenantBy = :tenant and permission.tenantBy = :tenant
          and permission.serviceId = :service and permission.code = :code and permission.enabled = true
        order by p.policyRuleId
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
}
