package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.UserDetailDto;
import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import io.vavr.control.Option;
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
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserQueryMapper {
    @Mapping(target = "userRoles", source = "memberships")
    @Mapping(target = "createdDate", expression = "java(toOption(user.getCreatedDate()).getOrNull())")
    UserDto toDto(User user, List<UserDto.UserRoleDto> memberships);

    UserDto.UserRoleDto toRoleDto(UserRole membership);

    UserDetailDto toDetailDto(User user);

    @Mapping(target = "deptName", ignore = true)
    UserInfoDto toInfoDto(User user);

    default <T> Option<T> toOption(Optional<T> value) {
        return Option.ofOptional(value);
    }
}
