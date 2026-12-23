package com.github.zeng.alt.security.core.web.config;

import com.github.zeng.alt.security.api.PasswordLoginHandler;
import com.github.zeng.alt.security.api.PasswordLoginQuery;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantDetail;
import io.vavr.collection.Iterator;
import io.vavr.control.Option;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 在 Spring Security 的实际密码校验前执行规则链，认证完成后再通知成功。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class PasswordAuthenticationProvider extends DaoAuthenticationProvider {

    private final List<PasswordLoginHandler> handlers;

    PasswordAuthenticationProvider(
            UserDetailsService users,
            PasswordEncoder encoder,
            List<PasswordLoginHandler> handlers
    ) {
        super(users);
        setPasswordEncoder(encoder);
        this.handlers = handlers;
    }

    @Override
    protected void additionalAuthenticationChecks(UserDetails user, UsernamePasswordAuthenticationToken request) {
        // Spring Security 7 在账号预检失败时也可能执行密码比对，这种情况不触发登录规则。
        if (!user.isEnabled() || !user.isAccountNonLocked() || !user.isAccountNonExpired()) {
            super.additionalAuthenticationChecks(user, request);
            return;
        }
        final PasswordLoginQuery account = account(user);
        Iterator.ofAll(handlers)
                .flatMap(handler -> handler.check(account))
                .headOption()
                .forEach(rejection -> {
                    throw rejection;
                });
        try {
            super.additionalAuthenticationChecks(user, request);
        } catch (BadCredentialsException failure) {
            handlers.forEach(handler -> handler.onBadCredentials(account));
            throw failure;
        }
    }

    @Override
    protected Authentication createSuccessAuthentication(Object principal, Authentication request, UserDetails user) {
        final Authentication authenticated = super.createSuccessAuthentication(principal, request, user);
        final PasswordLoginQuery account = account(user);
        handlers.forEach(handler -> handler.onSuccess(account));
        return authenticated;
    }

    private PasswordLoginQuery account(UserDetails user) {
        final String tenant = user instanceof TenantDetail detail && StringUtils.hasText(detail.getTenantName())
                ? detail.getTenantName()
                : Option.of(TenantContextHolder.getTenantId()).getOrElse("");
        return new PasswordLoginQuery(tenant, user.getUsername());
    }
}
