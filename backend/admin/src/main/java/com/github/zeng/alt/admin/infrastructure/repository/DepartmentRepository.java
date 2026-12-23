package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.Department;
import com.github.zeng.alt.admin.infrastructure.projection.DepartmentPatchCmd;
import com.github.zeng.alt.admin.infrastructure.projection.DeptTreeEntityDto;
import com.github.zeng.alt.domain.base.BaseRepository;
import com.github.zeng.alt.rest.annotation.CrudRest;

import java.util.List;
import java.util.Set;

@CrudRest(path = "/v1/dept", patchType = DepartmentPatchCmd.class,
        tree = true, treeType = DeptTreeEntityDto.class, sort = true, listAll = true)
public interface DepartmentRepository extends BaseRepository<Department, Long> {

    List<Department> findByTenantByAndEnabledTrueOrderByDeptNameAsc(String tenant);

    List<Department> findByParentIsNull();

    long countByTenantByAndDeptIdInAndEnabledTrue(String tenant, Set<Long> deptIds);
}
