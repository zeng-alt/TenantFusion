package com.github.zeng.alt.admin.interfaces.mapper;

import com.github.zeng.alt.admin.domain.command.CreateUserCmd;
import com.github.zeng.alt.admin.domain.command.PatchUserCmd;
import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.query.api.dto.CreateUserDto;
import com.github.zeng.alt.admin.query.api.dto.PatchProfileDto;
import com.github.zeng.alt.admin.query.api.dto.PatchUserDto;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 将用户管理的 HTTP 请求映射为领域命令入参。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface UserCommandMapper {
    @Mapping(target = "details", source = "dto")
    CreateUserCmd toCommand(CreateUserDto dto);

    UserAccount.Details toDetails(CreateUserDto dto);

    PatchUserCmd toCommand(PatchUserDto dto);

    UserAccount.Profile toProfile(PatchProfileDto dto);

    default <T> Option<T> toOption(@Nullable T value) {
        return Option.of(value);
    }

    default Set<Long> toInitialRoles(@Nullable List<Long> roleIds) {
        return Option.of(roleIds).getOrElse(List.of()).stream().filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }
}
