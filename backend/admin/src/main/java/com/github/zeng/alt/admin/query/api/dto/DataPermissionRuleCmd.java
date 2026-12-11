package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.security.data.scope.DataPermissionScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * 保存当前租户的数据权限规则。
 *
 * @param permission 受数据范围过滤的查询权限码
 * @param roleCode 授权角色编码
 * @param scope 数据范围
 * @param departmentIds 指定部门范围的部门 ID
 * @param enabled 是否生效
 * @param serviceId 所属服务，空值选 Admin 自身的查询
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRuleCmd(
    @NotBlank @Size(max = 256) String permission,
    @NotBlank @Size(max = 64) String roleCode,
    @NotBlank @Pattern(regexp = DataPermissionScope.CODE_PATTERN) String scope,
    @NotNull Set<@NotNull @Positive Long> departmentIds,
    @NotNull Boolean enabled,
    @Size(max = 100) String serviceId
) {
}
