package com.github.zeng.alt.admin.domain.port.security;

import java.util.List;

/**
 * 用户写入引起的角色缓存失效及停用会话撤销。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserAccountSecurity {
    void update(Long userId, boolean disabled);

    void invalidateRoles(List<Long> userIds);
}
