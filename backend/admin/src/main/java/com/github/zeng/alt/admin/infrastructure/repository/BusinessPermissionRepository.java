package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.domain.base.BaseRepository;
import io.vavr.control.Option;

import java.util.List;

/**
 * 在当前租户的权限主表管理服务声明的业务权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface BusinessPermissionRepository extends BaseRepository<BusinessPermission, Long> {
    List<BusinessPermission> findByTenantByAndServiceId(String tenant, String service);

    List<BusinessPermission> findByTenantByAndResourceTypeAndEnabledTrueOrderByServiceIdAscCodeAsc(
            String tenant, String type);

    List<BusinessPermission> findByTenantByAndServiceIdAndResourceTypeAndEnabledTrueOrderByCode(
            String tenant, String service, String type);

    Option<BusinessPermission> findByTenantByAndServiceIdAndResourceTypeAndCodeAndEnabledTrue(
            String tenant, String service, String type, String code);
}
