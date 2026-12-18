package com.github.zeng.alt.security.jwt;

import com.github.zeng.alt.security.api.LoginHelper;
import com.github.zeng.alt.security.api.LoginResponse;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.web.support.LoginLogHandler;
import io.vavr.control.Option;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Map;

@CommonsLog
@RequiredArgsConstructor
public class JwtLoginHelper implements LoginHelper {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtStorage jwtStorage;
    private final JwtProperties jwtProperties;
    private final ApplicationEventPublisher eventPublisher;

    /** 保留手动构造入口；需要登录审计时请传入 ApplicationEventPublisher。 */
    public JwtLoginHelper(
            AuthenticationManager authenticationManager,
            JwtTokenProvider jwtTokenProvider,
            JwtStorage jwtStorage,
            JwtProperties jwtProperties
    ) {
        this(authenticationManager, jwtTokenProvider, jwtStorage, jwtProperties, event -> { });
    }

    @Override
    public String name() {
        return "jwt";
    }

    @Override
    public LoginResponse login(String username, String password) {
        return login(username, password, false);
    }

    /** 为已认证用户签发凭证，并在启用记住我时把 Refresh Token 写入 HTTP Cookie。 */
    @Override
    public LoginResponse reset(SecurityUser user, boolean rememberMe, HttpServletRequest request, HttpServletResponse response) {
        LoginResponse reset = reset(user, rememberMe);
        Map<String, Object> attributes = reset.getAttributes();
        if (rememberMe) {
            response.addCookie(JwtCookieHelper.create(jwtProperties, request, String.valueOf(attributes.get("refreshToken")),
                    jwtProperties.getRememberMeExpiration().intValue()));
        }
        return reset;
    }

    /** 为已认证用户重新签发并登记凭证，例如切换角色后让新 Access Token 携带当前角色。 */
    @Override
    public LoginResponse reset(SecurityUser user, boolean rememberMe) {
        String token = jwtTokenProvider.createToken(user);
        String cacheKey = jwtTokenProvider.getAccessCacheKey(token);
        jwtStorage.setAccessToken(
                cacheKey,
                user.getUsername()
        );
        LoginResponse loginResponse = LoginResponse.ofUser(user);
        loginResponse.attribute("accessToken", token);

        if (rememberMe) {
            String refreshToken = jwtTokenProvider.createRefreshToken(user);
            String refreshCacheKey = jwtTokenProvider.getRefreshCacheKey(refreshToken);
            jwtStorage.setRefreshToken(
                    refreshCacheKey,
                    user.getUsername()
            );
            loginResponse.attribute("refreshToken", refreshToken);
        }
        return loginResponse;
    }

    /** 程序化登录入口。校验账号密码后登记凭证，并在启用记住我时把 Refresh Token 放入返回结果。 */
    @Override
    public LoginResponse login(String username, String password, boolean rememberMe) {
        final SecurityUser user = new LoginLogHandler(eventPublisher)
                .authenticate(authenticationManager, username, password);

        String jwt = jwtTokenProvider.createToken(user);
        String cacheKey = jwtTokenProvider.getAccessCacheKey(jwt);
        if (cacheKey != null) {
            jwtStorage.setAccessToken(cacheKey, user.getUsername());
        }

        LoginResponse response = LoginResponse.ofUser(user)
                .attribute("accessToken", jwt)
                .attribute("tokenType", jwtProperties.getTokenType())
                .attribute("expiresIn", jwtProperties.getExpiration());

        if (rememberMe) {
            String refreshToken = jwtTokenProvider.createRefreshToken(user);
            String refreshCacheKey = jwtTokenProvider.getRefreshCacheKey(refreshToken);
            if (refreshCacheKey != null) {
                jwtStorage.setRefreshToken(
                        refreshCacheKey,
                        user.getUsername()
                );
            }
            response.attribute("refreshToken", refreshToken);
            response.attribute("refreshExpiresIn", jwtProperties.getRememberMeExpiration());
        }

        return response;
    }

    /** 撤销当前请求携带的凭证。先根据 Authorization 中的 Access Token 定位会话，再处理刷新凭证。 */
    @Override
    public void logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith(jwtProperties.getTokenType())) {
            return;
        }
        String token = authHeader.substring(jwtProperties.getTokenType().length());
        String cacheKey = jwtTokenProvider.getAccessCacheKey(token);
        if (cacheKey != null) {
            jwtStorage.removeToken(cacheKey);
        }
        cleanRefreshTokens(request);
    }

    /** 让下一次请求用原刷新凭证读取最新角色和部门。 */
    @Override
    public void invalidateIdentity(String id) {
        jwtStorage.removeAllToken(jwtTokenProvider.getAccessCachePrefix(id));
    }

    /**
     * 撤销当前租户下该用户的所有登录会话。
     * 同时删除 Access Token 和 Refresh Token 的缓存键，避免旧会话通过自动刷新重新建立。
     *
     * @param id 用户 ID
     */
    @Override
    public void logout(String id) {
        invalidateIdentity(id);
        jwtStorage.removeAllToken(jwtTokenProvider.getRefreshCachePrefix(id));
    }

    private void cleanRefreshTokens(HttpServletRequest request) {
        Option.of(request.getHeader(jwtProperties.getRefreshTokenHeader())).filter(StringUtils::hasText)
                .orElse(() -> Option.of(request.getCookies()).map(Arrays::stream)
                        .flatMap(cookies -> Option.ofOptional(cookies
                                .filter(cookie -> jwtProperties.getRefreshCookieName().equals(cookie.getName()))
                                .map(Cookie::getValue).findFirst())))
                .flatMap(token -> Option.of(jwtTokenProvider.getRefreshCacheKey(token)))
                .peek(jwtStorage::removeToken);
    }

    @Override
    public SecurityUser getCurrentUser() {
        return UserContextHolder.getSecurityUser();
    }
}
