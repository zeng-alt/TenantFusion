package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * 替换指定方法权限授予的角色。
 *
 * @param roleCodes 同租户角色编码，空集合表示撤销该方法的全部授权
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record RoleOperationCmd(
    @NotNull Set<@NotBlank @Size(max = 64) String> roleCodes
) {
}
