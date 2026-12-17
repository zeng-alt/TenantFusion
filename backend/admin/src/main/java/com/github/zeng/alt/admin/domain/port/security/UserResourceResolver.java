package com.github.zeng.alt.admin.domain.port.security;

import com.github.zeng.alt.security.abac.AbacResourceResolver;
import com.github.zeng.alt.security.abac.AbacResourceType;

/**
 * 命令授权时读取目标用户的可信属性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AbacResourceType(AbacUserDto.class)
public interface UserResourceResolver extends AbacResourceResolver<AbacUserDto> {
}
