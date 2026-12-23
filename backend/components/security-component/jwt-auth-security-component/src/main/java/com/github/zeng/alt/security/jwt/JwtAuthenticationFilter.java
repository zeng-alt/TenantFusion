package com.github.zeng.alt.security.jwt;

import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.TenantSwitchTemplate;
import com.github.zeng.alt.security.core.properties.LoginProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;
import lombok.extern.apachecommons.CommonsLog;
import org.jspecify.annotations.NonNull;
import org.springframework.core.log.LogMessage;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.filter.OncePerRequestFilter;

@CommonsLog
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final RequestAttributeSecurityContextRepository requestContexts = new RequestAttributeSecurityContextRepository();
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtStorage jwtStorage;
    private final String headerName;
    private final RequestMatcher loginRequestMatcher;
    private final String newAccessTokenHeader;
    private final String refreshCookieName;
    private final String refreshTokenHeader;
    private final Option<UserDetailsService> userDetailsService;
    private final Option<TenantSwitchTemplate> tenantSwitch;

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            JwtStorage jwtStorage,
            UserDetailsService userDetailsService,
            String headerName,
            LoginProperties loginProperties,
            String newAccessTokenHeader,
            String refreshCookieName
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtStorage = jwtStorage;
        this.headerName = headerName;
        this.userDetailsService = Option.of(userDetailsService);
        this.tenantSwitch = Option.none();
        this.loginRequestMatcher = PathPatternRequestMatcher.withDefaults()
                .matcher(loginProperties.getMethod(), loginProperties.getLoginPath());
        this.newAccessTokenHeader = newAccessTokenHeader;
        this.refreshCookieName = refreshCookieName;
        this.refreshTokenHeader = "X-Refresh-Token";
    }

    /**
     * 签发端提供权威账户查询；只验签端依赖共享 Token 缓存，不加载本地用户或执行刷新。
     */
    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            JwtStorage jwtStorage,
            Option<UserDetailsService> userDetailsService,
            JwtProperties properties
    ) {
        this(jwtTokenProvider, jwtStorage, userDetailsService, properties, Option.none());
    }

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            JwtStorage jwtStorage,
            Option<UserDetailsService> userDetailsService,
            JwtProperties properties,
            Option<TenantSwitchTemplate> tenantSwitch
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtStorage = jwtStorage;
        this.userDetailsService = userDetailsService;
        this.tenantSwitch = tenantSwitch;
        this.headerName = "Authorization";
        this.loginRequestMatcher = PathPatternRequestMatcher.withDefaults()
                .matcher(properties.getLogin().getMethod(), properties.getLogin().getLoginPath());
        this.newAccessTokenHeader = properties.getNewAccessTokenHeader();
        this.refreshCookieName = properties.getRefreshCookieName();
        this.refreshTokenHeader = properties.getRefreshTokenHeader();
    }

    /** 保留已建立的内部服务身份。对外部请求先恢复登录身份，再处理 {@code X-Active-Tenant} 切换。 */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof ServiceCallAuthentication internal
                && internal.isAuthenticated()) {
            filterChain.doFilter(request, response);
            return;
        }
        final String authHeader = request.getHeader(headerName);
        if (loginRequestMatcher.matches(request) || authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        final Option<SecurityUser> user = resolveUser(authHeader.substring(7), request, response);
        log.debug(LogMessage.format("JWT request: method=%s path=%s userRestored=%s",
                request.getMethod(), request.getRequestURI(), user.isDefined()));
        if (user.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }
        final String selectedTenant = request.getHeader("X-Active-Tenant");
        if (StringUtils.hasText(selectedTenant)) {
            final Either<String, String> selected = selectTenant(user.get(), selectedTenant.trim(), request, response);
            if (selected.isLeft()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, selected.getLeft());
                return;
            }
            user.get().setActiveTenant(selected.get());
            TenantContextHolder.switchTenant(selected.get());
        }
        final var authentication = UsernamePasswordAuthenticationToken.authenticated(user.get(), null, user.get().getAuthorities());
        authentication.setDetails(request.getAttribute(VerifiedUserSession.class.getName()));
        final var context = SecurityContextHolder.getContext();
        context.setAuthentication(authentication);
        try {
            // 异步响应再次派发时只沿用本次请求的认证，不创建 HTTP 会话。
            requestContexts.saveContext(context, request, response);
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Access Token 过期或查不到会话键时尝试刷新。签名无效等校验失败直接结束 JWT 认证。 */
    private Option<SecurityUser> resolveUser(
            String token, HttpServletRequest request, HttpServletResponse response
    ) {
        final JwtTokenProvider.TokenParseResult parsed = jwtTokenProvider.parseAccessToken(token);
        log.debug(LogMessage.format("JWT validation: method=%s path=%s status=%s",
                request.getMethod(), request.getRequestURI(), parsed.result()));
        return switch (parsed.result()) {
            case VALID -> restoreAccessUser(parsed.jwt(), request)
                    .orElse(() -> refreshUser(token, request, response));
            case EXPIRED -> refreshUser(token, request, response);
            case INVALID -> Option.none();
        };
    }

    /**
     * 验签通过后以缓存键确认会话仍有效，直接从声明恢复身份，无需查询账号。
     * 同时记录已验证的会话键和过期时间，供内部服务调用使用。
     */
    private Option<SecurityUser> restoreAccessUser(Jwt jwt, HttpServletRequest request) {
        return Option.of(jwtTokenProvider.getAccessCacheKey(jwt))
                .filter(jwtStorage::hasToken)
                .map(key -> {
                    TenantContextHolder.switchTenant(jwtTokenProvider.getClaimTenant(jwt));
                    request.setAttribute(VerifiedUserSession.class.getName(),
                            new VerifiedUserSession(key, jwt.getExpiresAt()));
                    return jwtTokenProvider.getUserFromClaims(jwt);
                });
    }

    /** 刷新时在登录租户查询当前账号，校验账号状态及用户 ID、租户是否与 Refresh Token 一致。 */
    private Option<SecurityUser> loadUser(Jwt jwt) {
        return userDetailsService.flatMap(service -> Try.of(
                        () -> Option.of(service.loadUserByUsername(jwt.getSubject())))
                        .recover(UsernameNotFoundException.class, ignored -> Option.none()).get())
                .filter(SecurityUser.class::isInstance).map(SecurityUser.class::cast)
                .peek(user -> log.debug(LogMessage.format(
                        "JWT user verification: active=%s idMatches=%s tenantMatches=%s",
                        user.isEnabled() && user.isAccountNonLocked()
                                && user.isAccountNonExpired() && user.isCredentialsNonExpired(),
                        Objects.equals(jwt.getClaimAsString("id"), user.getId()),
                        Objects.equals(jwtTokenProvider.getClaimTenant(jwt), user.getTenant())
                )))
                .filter(user -> user.isEnabled() && user.isAccountNonLocked()
                        && user.isAccountNonExpired() && user.isCredentialsNonExpired())
                .filter(user -> Objects.equals(jwt.getClaimAsString("id"), user.getId())
                        && Objects.equals(jwtTokenProvider.getClaimTenant(jwt), user.getTenant()))
                .peek(SecurityUser::eraseCredentials);
    }

    /**
     * 签发端先验证 Refresh Token 及其缓存键，再切回登录租户读取当前账号。
     * 旧 Access Token 中的角色只用于恢复选择，且必须仍属于该账号。
     */
    private Option<SecurityUser> refreshUser(
            String oldToken, HttpServletRequest request, HttpServletResponse response
    ) {
        if (userDetailsService.isEmpty()) {
            return Option.none();
        }
        return refreshToken(request).map(jwtTokenProvider::parseRefreshToken)
                .filter(parsed -> parsed.result() == JwtTokenProvider.TokenValidationResult.VALID)
                .map(JwtTokenProvider.TokenParseResult::jwt)
                .filter(jwt -> jwtStorage.hasToken(jwtTokenProvider.getRefreshCacheKey(jwt)))
                .peek(jwt -> TenantContextHolder.switchTenant(jwtTokenProvider.getClaimTenant(jwt)))
                .flatMap(this::loadUser)
                .peek(user -> restoreCurrentRole(user, jwtTokenProvider.getCurrentRoleFromExpiredToken(oldToken)))
                .peek(user -> refreshAccessToken(user, oldToken, request, response));
    }

    private void restoreCurrentRole(SecurityUser user, String currentRole) {
        Option.of(currentRole).filter(role -> user.getRoles().stream()
                        .anyMatch(authority -> role.equalsIgnoreCase(authority.getAuthority())))
                .peek(role -> user.setCurrentRole(new SimpleGrantedAuthority(role)));
    }

    /** 登记新 Access Token 的会话键、清理旧键，并通过配置的响应头把新凭证交给客户端。 */
    private void refreshAccessToken(SecurityUser user, String oldToken, HttpServletRequest request, HttpServletResponse response) {
        final String replacement = jwtTokenProvider.createToken(user);
        final var parsed = jwtTokenProvider.parseAccessToken(replacement);
        final String sessionKey = jwtTokenProvider.getAccessCacheKey(parsed.jwt());
        jwtStorage.setAccessToken(sessionKey, user.getUsername());
        request.setAttribute(VerifiedUserSession.class.getName(), new VerifiedUserSession(sessionKey, parsed.jwt().getExpiresAt()));
        Option.of(jwtTokenProvider.getCacheKeyFromExpiredToken(oldToken)).peek(jwtStorage::removeToken);
        response.setHeader(newAccessTokenHeader, replacement);
    }

    /** 优先从配置的请求头读取 Refresh Token，请求头为空时再读取 Cookie。 */
    private Option<String> refreshToken(HttpServletRequest request) {
        return Option.of(request.getHeader(refreshTokenHeader)).filter(StringUtils::hasText)
                .orElse(() -> Option.of(request.getCookies()).map(Arrays::stream)
                        .flatMap(cookies -> Option.ofOptional(cookies
                                .filter(cookie -> refreshCookieName.equals(cookie.getName()))
                                .map(Cookie::getValue).findFirst())));
    }

    /** 设置租户时清空旧的路由信息，让后续查询按当前租户重新解析数据源。 */
    private Either<String, String> selectTenant(
            SecurityUser user, String tenant, HttpServletRequest request, HttpServletResponse response
    ) {
        if (RequestContextHolder.getRequestAttributes() != null) {
            return tenantSwitch.toEither("无权切换租户").flatMap(template -> template.select(user, tenant));
        }
        final var attributes = new ServletRequestAttributes(request, response);
        RequestContextHolder.setRequestAttributes(attributes);
        try {
            return tenantSwitch.toEither("无权切换租户").flatMap(template -> template.select(user, tenant));
        } finally {
            RequestContextHolder.resetRequestAttributes();
            attributes.requestCompleted();
        }
    }
}
