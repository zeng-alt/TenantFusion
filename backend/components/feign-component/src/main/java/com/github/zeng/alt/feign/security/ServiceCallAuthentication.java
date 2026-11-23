package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import com.github.zeng.alt.security.api.SecurityUser;
import io.vavr.control.Option;
import java.util.Collection;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * 携带统一凭据授权快照的内部身份，用户权限与服务权限分别保留。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class ServiceCallAuthentication extends AbstractAuthenticationToken {
    @Getter
    private final ServiceCredentialDto service;
    @Getter
    private final ServiceCallMode mode;
    private final Option<SecurityUser> user;
    private final Option<String> ticket;

    public ServiceCallAuthentication(
            ServiceCredentialDto service,
            ServiceCallMode mode,
            Option<SecurityUser> user,
            Option<String> ticket
    ) {
        super(user.<Collection<? extends GrantedAuthority>>map(SecurityUser::getAuthorities)
                .getOrElse(() -> service.scopes().stream()
                        .map(SimpleGrantedAuthority::new).toList()));
        this.service = service;
        this.mode = mode;
        this.user = user;
        this.ticket = ticket;
        super.setAuthenticated(true);
    }

    public String getClientId() {
        return service.serviceId();
    }

    @Override
    public Object getPrincipal() {
        return user.<Object>map(identity -> identity).getOrElse(service.serviceId());
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    public Option<String> getUserTicket() {
        return ticket;
    }
}
