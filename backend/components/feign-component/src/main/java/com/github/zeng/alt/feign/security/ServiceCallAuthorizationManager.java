package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.security.api.AuthorizationManagerProvider;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * 授予匹配的 SERVICE 接口和显式配置的用户委托接口。其他 USER 调用遵循宿主用户授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ServiceCallAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext>,
        AuthorizationManagerProvider<RequestAuthorizationContext>, Ordered {
    private final ServiceCallPolicy policy;

    @Override
    public AuthorizationManager<RequestAuthorizationContext> get() {
        return this;
    }

    @Override
    public boolean supplemental() {
        return true;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public AuthorizationDecision authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context) {
        if (!(authentication.get() instanceof ServiceCallAuthentication call) || !call.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        return new AuthorizationDecision(policy.resolve(context.getRequest())
                .exists(rule -> rule.grants(call.getMode())));
    }
}
