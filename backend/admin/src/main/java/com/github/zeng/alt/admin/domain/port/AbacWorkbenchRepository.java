package com.github.zeng.alt.admin.domain.port;

import com.github.zeng.alt.admin.domain.model.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import io.vavr.control.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * 提供当前租户下 ABAC 权限目录和策略的只读视图。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacWorkbenchRepository {
    List<SecurityOperationVO> listPermissions(String tenant);

    Page<AbacPermissionCatalogVO> pagePermissions(String tenant, String serviceId, String keyword, Pageable pageable);

    List<String> listPermissionServices(String tenant);

    List<AbacPolicyDto> listPolicies(String tenant, String permission);

    Page<AbacWorkbenchPolicyVO> pagePolicies(
            String tenant, Long permissionId, Boolean preAuth, String keyword, Pageable pageable
    );

    Option<AbacPolicyDto> findPolicy(String tenant, Long permissionId, Long id);
}
