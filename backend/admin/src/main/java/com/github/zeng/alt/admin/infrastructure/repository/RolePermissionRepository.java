package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.domain.base.BaseRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.Set;

public interface RolePermissionRepository extends BaseRepository<RolePermission, Long> {

    List<RolePermission> findByRoleId(Long roleId);

    void deleteByRoleIdIn(Iterable<Long> ids);

    boolean existsByTenantByAndRoleRoleIdAndPermissionPermissionId(String tenant, Long roleId, Long permissionId);

    @Modifying
    @Query(value = """
            update main_role_permission set is_deleted = false, last_modified_date = current_timestamp
            where tenant_by = :tenant and role_id = :roleId and permission_id = :permissionId and is_deleted = true
            """, nativeQuery = true)
    int reactivateBusinessGrant(String tenant, Long roleId, Long permissionId);

    @Query("""
            select grant from RolePermission grant join fetch grant.role role
            where grant.tenantBy = :tenant and role.tenantBy = :tenant
              and grant.permission.permissionId = :permissionId
            """)
    List<RolePermission> listBusinessGrants(String tenant, Long permissionId);

    @Query("""
            select distinct role.code from RolePermission grant join grant.role role
            where grant.tenantBy = :tenant and role.tenantBy = :tenant and role.enabled = true
              and grant.permission.permissionId = :permissionId and role.code in :roles
            """)
    Set<String> listGrantedRoles(String tenant, Long permissionId, Set<String> roles);

    @Query("""
            select distinct role.code as roleCode, operation.code as permissionCode
              from RolePermission grant join grant.role role
              join AbacPermissionResource operation on operation.permissionId = grant.permission.permissionId
            where grant.tenantBy = :tenant and role.tenantBy = :tenant and operation.tenantBy = :tenant
              and operation.serviceId = :service
              and operation.enabled = true and role.enabled = true and role.code in :roles
            """)
    List<MethodOperation> listMethodOperations(String tenant, String service, Set<String> roles);

    /** 单个角色授予的 ABAC 方法编码。 */
    interface MethodOperation {
        String getRoleCode();

        String getPermissionCode();
    }
}
