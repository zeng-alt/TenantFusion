package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.admin.domain.port.security.UserResourceResolver;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.security.abac.AbacMethodContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 根据方法参数 {@code id} 读取数据库用户并返回授权快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
@Component
public class JpaUserResourceResolver implements UserResourceResolver {
    private final UserRepository users;
    private final AbacUserMapper mapper;

    @Override
    public AbacUserDto resolve(AbacMethodContext context) {
        return users.findById(context.getParameter("id", Long.class))
                .map(mapper::toDto)
                .getOrElseThrow(() -> new IllegalStateException("目标用户不存在"));
    }
}
