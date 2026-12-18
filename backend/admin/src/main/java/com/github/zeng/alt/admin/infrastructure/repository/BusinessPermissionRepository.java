package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * 在当前租户的权限主表管理服务声明的业务权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface BusinessPermissionRepository extends BaseRepository<BusinessPermission, Long> {
    List<BusinessPermission> findByTenantBy(String tenant);

    List<BusinessPermission> findByTenantByAndServiceId(String tenant, String service);

    List<BusinessPermission> findByTenantByAndResourceTypeAndEnabledTrueOrderByServiceIdAscCodeAsc(
            String tenant, String type);

    @Query("""
            select new com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO(
                permission.permissionId, permission.code, permission.name, permission.resourceCode, permission.serviceId,
                coalesce(permission.enabled, false))
            from DataPermissionResource permission
            where permission.tenantBy = :tenant and permission.code = permission.resourceCode
              and (:serviceId = '' or permission.serviceId = :serviceId)
              and (:keyword = '' or locate(:keyword, lower(permission.code)) = 1
                   or locate(:keyword, lower(permission.name)) > 0)
            order by case when lower(permission.code) = :keyword then 0
                          when locate(:keyword, lower(permission.code)) = 1 then 1 else 2 end,
                     permission.serviceId, permission.code, permission.permissionId
            """)
    Page<DataPermissionCatalogVO> pageDataOperations(String tenant, String serviceId, String keyword, Pageable pageable);

    @Query("""
            select distinct permission.serviceId from DataPermissionResource permission
            where permission.tenantBy = :tenant and permission.code = permission.resourceCode
            order by permission.serviceId
            """)
    List<String> listDataOperationServices(String tenant);

    @Query("""
            select permission from AbacPermissionResource permission
            where permission.tenantBy = :tenant and permission.enabled = true
              and permission.serviceId <> ''
              and (:serviceId = '' or permission.serviceId = :serviceId)
              and (:keyword = '' or locate(:keyword, lower(permission.code)) > 0
                   or locate(:keyword, lower(permission.name)) > 0)
            order by case when lower(permission.code) = :keyword then 0
                          when locate(:keyword, lower(permission.code)) = 1 then 1 else 2 end,
                     permission.serviceId, permission.code, permission.permissionId
            """)
    Page<AbacPermissionResource> pageAbacOperations(String tenant, String serviceId, String keyword, Pageable pageable);

    @Query("""
            select distinct permission.serviceId from AbacPermissionResource permission
            where permission.tenantBy = :tenant and permission.enabled = true
              and permission.serviceId <> ''
            order by permission.serviceId
            """)
    List<String> listAbacOperationServices(String tenant);

    List<BusinessPermission> findByTenantByAndServiceIdAndResourceTypeAndEnabledTrueOrderByCode(
            String tenant, String service, String type);

    Option<BusinessPermission> findByTenantByAndServiceIdAndResourceTypeAndCodeAndEnabledTrue(
            String tenant, String service, String type, String code);

    /** 查询方法权限的启用状态时只读取 ABAC 定义的主键。 */
    @Query("""
            select permission.permissionId from AbacPermissionResource permission
            where permission.tenantBy = :tenant and permission.serviceId = :service
              and permission.code = :code and permission.enabled = true
            """)
    Option<Long> findEnabledAbacPermissionId(String tenant, String service, String code);

    /** 保存 DATA 规则时锁定权限定义，串行化同一数据资源的查重和写入。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select permission from DataPermissionResource permission
            where permission.tenantBy = :tenant and permission.code = permission.resourceCode and permission.serviceId = :serviceId
              and permission.code = :code and permission.enabled = true
            """)
    Option<DataPermissionResource> findDataPermissionForUpdate(String tenant, String serviceId, String code);
}
