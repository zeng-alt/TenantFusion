package com.github.zeng.alt.admin.infrastructure.repository;


import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO.RoleVO;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.projection.RoleDto;
import com.github.zeng.alt.domain.base.BaseRepository;
import com.github.zeng.alt.rest.annotation.CrudRest;
import io.vavr.control.Option;

import java.util.List;
import java.util.Set;

@CrudRest(path = "/v1/role", listType = RoleDto.class, listAll = true, create = false, patch = false, delete = false, sort = true)
public interface RoleRepository extends BaseRepository<Role, Long> {
    Option<Role> findByTenantByAndCodeAndEnabledTrue(String tenant, String code);

    List<Role> findByTenantByAndCodeInAndEnabledTrue(String tenant, Set<String> codes);

    List<RoleVO> findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc(String tenant);
}
