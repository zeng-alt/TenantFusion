package com.github.zeng.alt.admin.infrastructure.repository;

import app.tozzi.core.JPASearchCore;
import app.tozzi.model.input.JPASearchInput.RootFilter;
import app.tozzi.util.ReflectionUtils;
import com.github.zeng.alt.admin.domain.model.UserDataPermission;
import com.github.zeng.alt.admin.domain.model.UserDetailDto;
import com.github.zeng.alt.admin.domain.model.UserDto;
import com.github.zeng.alt.admin.domain.model.UserInfoDto;
import com.github.zeng.alt.admin.domain.model.UserQuery;
import com.github.zeng.alt.admin.domain.model.UserSearchQuery;
import com.github.zeng.alt.admin.domain.port.UserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.entity.QUser;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.querydsl.core.BooleanBuilder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 在受数据权限保护的查询内完成持久化读取和投影映射。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class JpaUserQueryRepository implements UserQueryRepository {
    private final UserRepository users;
    private final UserQueryMapper mapper;
    private final EntityManager entityManager;
    private final UserQueryRoleResolver roles;

    @Override
    @DataPermission(resource = User.class, permission = UserDataPermission.LIST, name = "用户列表")
    public Page<UserDto> page(UserQuery query, Pageable pageable) {
        final QUser user = QUser.user;
        final var filter = new BooleanBuilder();
        Option.of(query.username()).filter(value -> !value.isBlank())
                .forEach(value -> filter.and(user.username.like("%" + value + "%")));
        Option.of(query.gender()).filter(value -> !value.isBlank())
                .forEach(value -> filter.and(user.gender.eq(value)));
        Option.of(query.deptId()).forEach(value -> filter.and(user.deptId.eq(value)));
        Option.of(query.enabled()).forEach(value -> filter.and(user.enabled.eq(value)));
        return toPage(users.findAll(filter, pageable));
    }

    @Override
    @DataPermission(resource = User.class, permission = UserDataPermission.DETAIL, name = "用户详情")
    public Either<String, Option<UserDetailDto>> findDetail(Long id) {
        return Either.right(Option.ofOptional(users.findOne(QUser.user.userId.eq(id))).map(mapper::toDetailDto));
    }

    @Override
    @DataPermission(resource = User.class, permission = UserDataPermission.INFO, name = "查询用户卡片")
    public Either<String, Option<UserInfoDto>> findInfo(Long id, String username) {
        final var predicate = id != null ? QUser.user.userId.eq(id) : QUser.user.username.eq(username);
        final var info = Option.ofOptional(users.findBy(predicate, query -> query.first()))
                .map(user -> {
                    final UserInfoDto dto = mapper.toInfoDto(user);
                    Option.of(user.getDeptId()).forEach(deptId -> entityManager.createQuery("""
                            select d.deptName from Department d where d.tenantBy = :tenant and d.deptId = :id
                            """, String.class).setParameter("tenant", user.getTenantBy())
                            .setParameter("id", deptId).getResultStream().findFirst().ifPresent(dto::setDeptName));
                    return dto;
                });
        return Either.right(info);
    }

    @Override
    @DataPermission(resource = User.class, permission = UserDataPermission.SEARCH, name = "用户高级搜索")
    public Either<String, Page<UserDto>> search(RootFilter filter, Pageable pageable) {
        final var fields = ReflectionUtils.getAllSearchableFields(UserSearchQuery.class);
        final Specification<User> specification = JPASearchCore.specification(filter, fields, Map.of(), Map.of());
        return Either.right(toPage(users.findAll(specification, pageable)));
    }

    private Page<UserDto> toPage(Page<User> page) {
        final var rolesByUserId = roles.resolve(TenantContextHolder.getTenantId(), page.getContent());
        return page.map(user -> mapper.toDto(user, rolesByUserId.getOrDefault(user.getUserId(), List.of())));
    }
}
