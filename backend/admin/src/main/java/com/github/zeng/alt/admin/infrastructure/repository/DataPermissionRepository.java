package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.domain.model.DataPermissionPageQuery;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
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
              and (coalesce(:#{#query.serviceId()}, '') = '' or operation.serviceId = :#{#query.serviceId()})
              and (coalesce(:#{#query.permission()}, '') = '' or operation.code = :#{#query.permission()})
              and (coalesce(:#{#query.roleCode()}, '') = '' or rule.roleCode = :#{#query.roleCode()})
              and (:roleKeyword = '' or locate(:roleKeyword, lower(rule.roleCode)) > 0 or exists (
                  select role.roleId from Role role where role.tenantBy = :tenant and role.code = rule.roleCode
                    and locate(:roleKeyword, lower(role.name)) > 0
              ))
            """)
    Page<DataPermissionEntity> page(String tenant, DataPermissionPageQuery query, String roleKeyword, Pageable pageable);

    @Query("""
            select rule from DataPermissionEntity rule join fetch rule.permission operation
            where rule.dataPermissionId = :id and rule.tenantBy = :tenant
              and operation.tenantBy = :tenant
            """)
    Option<DataPermissionEntity> findBusinessRule(Long id, String tenant);

    /** 判断同一查询权限和角色是否已有其他规则，编辑时排除当前规则。 */
    @Query("""
            select count(rule) > 0 from DataPermissionEntity rule
            where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
              and rule.roleCode = :roleCode and (:editingId is null or rule.dataPermissionId <> :editingId)
            """)
    boolean existsOtherRule(String tenant, Long permissionId, String roleCode, @Nullable Long editingId);
}
