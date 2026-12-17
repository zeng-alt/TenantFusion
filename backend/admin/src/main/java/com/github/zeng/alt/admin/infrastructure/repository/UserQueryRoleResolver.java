package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 按当前页的用户 ID 批量读取角色并分组，供列表投影直接使用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class UserQueryRoleResolver {
    private final EntityManager entityManager;
    private final UserQueryMapper mapper;

    /** 批量映射当前页的角色关联，结果按用户 ID 索引。 */
    public Map<Long, List<UserDto.UserRoleDto>> resolve(String tenant, List<User> users) {
        if (users.isEmpty()) {
            return Map.of();
        }
        return entityManager.createQuery("""
                select relation.user.userId as userId, relation as membership
                from UserRole relation join fetch relation.role role
                where relation.tenantBy = :tenant and relation.user.tenantBy = :tenant
                  and role.tenantBy = :tenant and relation.user.userId in :ids
                """, Tuple.class).setParameter("tenant", tenant)
                .setParameter("ids", users.stream().map(User::getUserId).toList()).getResultList().stream()
                .collect(Collectors.groupingBy(row -> row.get("userId", Long.class),
                        Collectors.mapping(row -> mapper.toRoleDto(row.get("membership", UserRole.class)),
                                Collectors.toList())));
    }
}
