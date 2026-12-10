package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

/**
 * 按当前租户和受管理资源访问持久化的数据权限规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionRepository extends BaseRepository<DataPermissionEntity, Long> {
    @Query("""
            select rule from DataPermissionEntity rule join fetch rule.permission operation
            where rule.tenantBy = :tenant and operation.tenantBy = :tenant
              and (:service = '' or operation.serviceId = :service)
              and (:permission = '' or operation.code = :permission)
              and (:roleCode = '' or rule.roleCode = :roleCode)
            """)
    Page<DataPermissionEntity> page(String tenant, String service, String permission, String roleCode, Pageable pageable);

    @Query("""
            select rule from DataPermissionEntity rule join fetch rule.permission operation
            where rule.dataPermissionId = :id and rule.tenantBy = :tenant
              and operation.tenantBy = :tenant
            """)
    Option<DataPermissionEntity> findBusinessRule(Long id, String tenant);
}
