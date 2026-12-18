package com.github.zeng.alt.admin.domain.port.security;

import java.util.List;

/**
 * 在事务提交后使相关用户的身份快照或全部登录凭证失效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserAccountSecurity {
    /** 角色或部门变化，允许用户用有效的刷新凭证续签。 */
    void invalidateIdentity(List<Long> userIds);

    /** 账号变化，撤销全部凭证。 */
    void revokeSessions(List<Long> userIds);
}
