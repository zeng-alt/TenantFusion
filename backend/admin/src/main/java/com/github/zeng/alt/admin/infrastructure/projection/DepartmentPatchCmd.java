package com.github.zeng.alt.admin.infrastructure.projection;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 部门局部更新。未传入的属性不参与合并，组织关系只允许通过父部门编号修改。
 *
 * @param deptName 部门名称
 * @param deptSort 显示顺序
 * @param enabled 是否启用
 * @param remark 备注
 * @param parentId 父部门编号
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DepartmentPatchCmd(
    String deptName,
    Integer deptSort,
    Boolean enabled,
    String remark,
    Long parentId
) {
}
