package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.security.api.AuthorizationManagerProvider;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * 只授予 SERVICE 身份匹配的内部接口；USER 身份继续执行宿主用户授权。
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
        if (!(authentication.get() instanceof ServiceCallAuthentication call)
                || !call.isAuthenticated() || call.getMode() != ServiceCallMode.SERVICE) {
            return new AuthorizationDecision(false);
        }
        return new AuthorizationDecision(policy.resolve(context.getRequest())
                .exists(rule -> rule.allows(call.getService(), context.getRequest(), call.getMode())));
    }
}
