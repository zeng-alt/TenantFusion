package com.github.zeng.alt.security.data.remote.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 当前服务的查询权限声明。
 *
 * @param definitions 已声明的查询权限
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionDefinitionsCmd(
    @NotNull List<@NotNull @Valid DataPermissionDefinitionDto> definitions
) {
}
