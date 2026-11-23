package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantRouting;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 验证服务身份与短期用户票据，建立请求上下文并在结束后恢复；异步派发复用已验证身份。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ServiceCallAuthenticationFilter extends OncePerRequestFilter {
    private static final String VERIFIED = ServiceCallAuthenticationFilter.class.getName() + ".verified";
    private final ServiceCallAuthenticationResolver resolver;
    private final AuthenticationEntryPoint entryPoint;
    private final AccessDeniedHandler denied;

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getDispatcherType() == DispatcherType.ASYNC
                && request.getAttribute(VERIFIED) instanceof ServiceCallAuthenticationResolver.ContextDto verified) {
            withContext(verified, request, response, chain);
            return;
        }
        if (List.of(ServiceCallHeaders.CLIENT, ServiceCallHeaders.KEY, ServiceCallHeaders.TARGET,
                ServiceCallHeaders.MODE, ServiceCallHeaders.TICKET).stream().noneMatch(name -> request.getHeader(name) != null)) {
            chain.doFilter(request, response);
            return;
        }
        final var identity = resolver.resolve(request);
        if (identity.isLeft()) {
            final var failure = identity.getLeft();
            if (failure.denied()) {
                denied.handle(request, response, new AccessDeniedException(failure.message()));
                return;
            }
            entryPoint.commence(request, response, new BadCredentialsException(failure.message()));
            return;
        }
        withContext(identity.get(), request, response, chain);
    }

    private void withContext(
            ServiceCallAuthenticationResolver.ContextDto verified,
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {
        final SecurityContext previous = SecurityContextHolder.getContext();
        final var tenant = new TenantContext(TenantContextHolder.getTenantId(), TenantContextHolder.getDatabase(),
                TenantContextHolder.getSchema(), TenantContextHolder.getRouting());
        try {
            final SecurityContext current = SecurityContextHolder.createEmptyContext();
            current.setAuthentication(verified.authentication());
            SecurityContextHolder.setContext(current);
            request.setAttribute(VERIFIED, verified);
            TenantContextHolder.clear();
            verified.tenant().peek(TenantContextHolder::setTenantId);
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.setContext(previous);
            TenantContextHolder.clear();
            TenantContextHolder.setTenantId(tenant.tenant());
            TenantContextHolder.setDatabase(tenant.database());
            TenantContextHolder.setSchema(tenant.schema());
            TenantContextHolder.setRouting(tenant.routing());
        }
    }

    private record TenantContext(String tenant, String database, String schema, TenantRouting routing) {
    }
}
