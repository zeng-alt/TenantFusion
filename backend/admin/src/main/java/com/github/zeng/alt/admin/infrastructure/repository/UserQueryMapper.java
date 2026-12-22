package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.UserDetailDto;
import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import io.vavr.control.Option;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.Optional;

/**
 * 用户查询结果映射，列表沿用原有 DTO 结构。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE,
        uses = UserAvatarTemplate.class, injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface UserQueryMapper {
    @Mapping(target = "avatar", source = "user.avatar", qualifiedByName = "avatarUrl")
    @Mapping(target = "userRoles", source = "memberships")
    @Mapping(target = "createdDate", expression = "java(toOption(user.getCreatedDate()).getOrNull())")
    UserDto toDto(User user, List<UserDto.UserRoleDto> memberships);

    UserDto.UserRoleDto toRoleDto(UserRole membership);

    @Mapping(target = "avatar", qualifiedByName = "avatarUrl")
    UserDetailDto toDetailDto(User user);

    @Mapping(target = "deptName", ignore = true)
    @Mapping(target = "avatar", qualifiedByName = "avatarUrl")
    UserInfoDto toInfoDto(User user);

    default <T> Option<T> toOption(Optional<T> value) {
        return Option.ofOptional(value);
    }
}
