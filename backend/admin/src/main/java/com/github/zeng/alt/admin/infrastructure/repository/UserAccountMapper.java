package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * 在用户领域实体和 JPA 存储状态之间映射账户的可写字段。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface UserAccountMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "id", source = "userId")
    @Mapping(target = "details", source = "entity")
    @Mapping(target = "profile", source = "entity")
    @Mapping(target = "passwordHash", source = "password")
    UserAccount toAccount(User entity);

    UserAccount.Details toDetails(User entity);

    UserAccount.Profile toProfile(User entity);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "username", source = "details.username")
    @Mapping(target = "enabled", source = "details.enabled")
    @Mapping(target = "deptId", source = "details.deptId")
    @Mapping(target = "nickName", source = "profile.nickName")
    @Mapping(target = "email", source = "profile.email")
    @Mapping(target = "gender", source = "profile.gender")
    @Mapping(target = "password", source = "passwordHash")
    void merge(UserAccount account, @MappingTarget User entity);

    default <T> Option<T> toOption(@Nullable T value) {
        return Option.of(value);
    }

    default <T> @Nullable T toColumn(Option<T> value) {
        return value.getOrNull();
    }
}
