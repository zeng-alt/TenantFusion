package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.security.api.SecurityUser;
import io.vavr.control.Option;
import java.util.Collection;
import java.util.List;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

/**
 * 共享凭据认证后的内部身份，USER 模式保留实际用户权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class ServiceCallAuthentication extends AbstractAuthenticationToken {
    @Getter
    private final String clientId;
    @Getter
    private final ServiceCallMode mode;
    private final Option<SecurityUser> user;
    private final Option<String> ticket;

    public ServiceCallAuthentication(
            String clientId,
            ServiceCallMode mode,
            Option<SecurityUser> user,
            Option<String> ticket
    ) {
        super(user.<Collection<? extends GrantedAuthority>>map(SecurityUser::getAuthorities)
                .getOrElse(List::of));
        this.clientId = clientId;
        this.mode = mode;
        this.user = user;
        this.ticket = ticket;
        super.setAuthenticated(true);
    }

    @Override
    public Object getPrincipal() {
        return user.<Object>map(identity -> identity).getOrElse(clientId);
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    public Option<String> getUserTicket() {
        return ticket;
    }
}
