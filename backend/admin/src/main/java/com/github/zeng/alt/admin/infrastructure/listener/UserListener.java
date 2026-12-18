package com.github.zeng.alt.admin.infrastructure.listener;

import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.AuthHelper;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PreRemove;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author zengJiaJun
 * @since 2026年07月22日
 * @version 1.0
 */
@Component
@RequiredArgsConstructor
public class UserListener {

    private final AuthHelper authHelper;
    private final ObjectProvider<UserAccountSecurity> security;

    @PreRemove
    public void preRemove(User user) {
        if (authHelper.hasSuperUser(user.getId())) {
            throw new BaseException("内置超级用户不能删除");
        }
    }

    /** 删除账号时同时撤销该账号的访问和刷新凭证。 */
    @PostRemove
    public void postRemove(User user) {
        security.getObject().revokeSessions(List.of(user.getUserId()));
    }
}
