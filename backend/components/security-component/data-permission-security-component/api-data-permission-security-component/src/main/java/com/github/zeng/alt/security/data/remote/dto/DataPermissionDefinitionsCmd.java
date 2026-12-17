package com.github.zeng.alt.security.data.remote.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 当前服务的数据资源声明。
 *
 * @param definitions 已声明的数据资源
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionDefinitionsCmd(
    @NotNull List<@NotNull @Valid DataPermissionDefinitionDto> definitions
) {
}
