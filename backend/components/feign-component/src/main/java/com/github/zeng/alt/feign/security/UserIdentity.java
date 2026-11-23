package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.security.api.SecurityUser;
import io.vavr.control.Option;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * 不含密码、JWT 和物理数据库信息的用户身份快照。
 *
 * @param id 用户编号
 * @param username 用户名
 * @param tenant 身份所属租户
 * @param roles 用户角色
 * @param currentRole 当前角色，未选择时为空字符串
 * @param attributes 已验证的必要身份属性
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserIdentity(
    String id,
    String username,
    String tenant,
    Set<String> roles,
    String currentRole,
    Map<String, String> attributes
) {
    public UserIdentity {
        roles = Set.copyOf(roles);
        attributes = Map.copyOf(attributes);
    }

    public SecurityUser toSecurityUser(String activeTenant) {
        final var user = SecurityUser.builder().id(id).username(username).tenant(tenant)
                .authorities(roles.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toSet())).build();
        if (!currentRole.isEmpty()) {
            user.setCurrentRole(new SimpleGrantedAuthority(currentRole));
        }
        if (Boolean.parseBoolean(attributes.get("departmentLoaded"))) {
            user.setIdentityDepartment(Option.of(attributes.get("departmentId")).map(Long::valueOf).getOrNull());
        }
        user.setActiveTenant(activeTenant);
        return user;
    }
}
