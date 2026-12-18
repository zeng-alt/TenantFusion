package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

/**
 * 按当前租户和受管理资源访问持久化的数据权限规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionRepository extends BaseRepository<DataPermissionEntity, Long> {
    void deleteByTenantByAndRoleCodeIn(String tenant, Set<String> roleCodes);

    @Query("""
            select rule.dataPermissionId from DataPermissionEntity rule
            where rule.tenantBy = :tenant and rule.dataPermissionId in :ids
              and rule.enabled = true and rule.permission.enabled = true
              and exists (select 1 from RolePermission assignment join assignment.role role
                where assignment.tenantBy = :tenant and role.tenantBy = :tenant and role.enabled = true
                  and role.code = rule.roleCode and assignment.permission.permissionId = rule.permission.permissionId)
            """)
    Set<Long> listEffectiveRuleIds(String tenant, List<Long> ids);

    @Query("""
            select rule from DataPermissionEntity rule join fetch rule.permission operation
            where rule.tenantBy = :tenant and operation.tenantBy = :tenant
              and operation.code = operation.resourceCode
              and (coalesce(:#{#query.serviceId}, '') = '' or operation.serviceId = :#{#query.serviceId})
              and (coalesce(:#{#query.resource}, '') = '' or operation.resourceCode = :#{#query.resource})
              and (coalesce(:#{#query.roleCode}, '') = '' or rule.roleCode = :#{#query.roleCode})
              and (:roleKeyword = '' or locate(:roleKeyword, lower(rule.roleCode)) > 0 or exists (
                  select role.roleId from Role role where role.tenantBy = :tenant and role.code = rule.roleCode
                    and locate(:roleKeyword, lower(role.name)) > 0
              ))
            """)
    Page<DataPermissionEntity> page(String tenant, DataPermissionPageQuery query, String roleKeyword, Pageable pageable);

    /** 资源已完成分页，批量加载其规则及指定部门，保留停用规则以便原位重新授权。 */
    @Query("""
            select rule from DataPermissionEntity rule
            join fetch rule.permission operation
            left join fetch rule.departmentIds
            where rule.tenantBy = :tenant and operation.tenantBy = :tenant
              and operation.code = operation.resourceCode
              and operation.permissionId in :permissionIds
            """)
    List<DataPermissionEntity> listByPermissionIds(String tenant, List<Long> permissionIds);

    @Query("""
            select rule from DataPermissionEntity rule join fetch rule.permission operation
            where rule.dataPermissionId = :id and rule.tenantBy = :tenant
              and operation.tenantBy = :tenant
              and operation.code = operation.resourceCode
            """)
    Option<DataPermissionEntity> findBusinessRule(Long id, String tenant);

    /** 判断同一数据资源和角色是否已有其他规则，编辑时排除当前规则。 */
    @Query("""
            select count(rule) > 0 from DataPermissionEntity rule
            where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
              and rule.roleCode = :roleCode and (:editingId is null or rule.dataPermissionId <> :editingId)
            """)
    boolean existsOtherRule(String tenant, Long permissionId, String roleCode, @Nullable Long editingId);
}
