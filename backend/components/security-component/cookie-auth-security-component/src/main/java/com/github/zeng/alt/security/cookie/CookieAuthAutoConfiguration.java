package com.github.zeng.alt.security.cookie;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.github.zeng.alt.security.core.properties.LoginProperties;
import com.github.zeng.alt.security.core.properties.LogoutProperties;
import com.github.zeng.alt.security.core.properties.UsernameLoginProperties;
import com.github.zeng.alt.security.core.web.SecurityBuilderCustomizer;
import com.github.zeng.alt.storage.StorageTemplate;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.util.List;

/**
 * Cookie 认证自动配置.
 * <p>
 * 通过 {@code security.cookie-auth.validation=true} 启用 Cookie 认证，使用
 * {@link UsernameLoginProperties} 配置登录路径和参数名，
 * {@link LogoutProperties} 配置退出路径。
 * <p>
 * 认证原理：登录成功后在缓存中创建会话，将 sessionId 写入 Cookie；
 * 每次请求从 Cookie 中读取 sessionId 并查询缓存验证身份。
 *
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年10月07日
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties({CookieAuthProperties.class})
public class CookieAuthAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "validation", havingValue = "true")
    public SessionManager sessionManager(StorageTemplate storageTemplate, CookieAuthProperties cookieAuthProperties) {
        if (!storageTemplate.opsForString().supportsPatternDeletion()) {
            throw new IllegalStateException("Cookie 会话校验需要支持按模式删除的存储实现");
        }
        return new SessionManager(storageTemplate, cookieAuthProperties.getExpiration());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public CookieAuthenticationSuccessHandler cookieAuthenticationSuccessHandler(
            SessionManager sessionManager,
            ObjectMapper objectMapper,
            CookieAuthProperties cookieAuthProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        return new CookieAuthenticationSuccessHandler(sessionManager, objectMapper, cookieAuthProperties, eventPublisher);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public CookieAuthenticationFailureHandler cookieAuthenticationFailureHandler(
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        return new CookieAuthenticationFailureHandler(objectMapper, eventPublisher);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public CookieLogoutHandler cookieLogoutHandler(
            SessionManager sessionManager,
            CookieAuthProperties cookieAuthProperties) {
        return new CookieLogoutHandler(sessionManager, cookieAuthProperties);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public CookieLogoutSuccessHandler cookieLogoutSuccessHandler(ObjectMapper objectMapper) {
        return new CookieLogoutSuccessHandler(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public CookieLoginHelper cookieLoginHelper(
            AuthenticationManager authenticationManager,
            SessionManager sessionManager,
            CookieAuthProperties cookieAuthProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        return new CookieLoginHelper(authenticationManager, sessionManager, cookieAuthProperties, eventPublisher);
    }

    @Bean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "validation", havingValue = "true")
    public SecurityBuilderCustomizer authCookieSecurityCustomizer(
            CookieAuthProperties cookieAuthProperties, SessionManager sessionManager, UserDetailsService users
    ) {
        return http -> {
            if (Boolean.TRUE.equals(cookieAuthProperties.getCsrfEnabled())) {
                http.csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CookieCsrfTokenRequestHandler()));
            }
            // ===== Cookie 认证过滤器（读取 Session Cookie）=====
            CookieAuthenticationFilter authFilter = new CookieAuthenticationFilter(
                    sessionManager,
                    cookieAuthProperties.getCookieName(),
                    cookieAuthProperties.getLogin(),
                    users
            );

            http
                    .addFilterBefore(authFilter, UsernamePasswordAuthenticationFilter.class);
        };
    }

    @Bean
    @ConditionalOnProperty(prefix = "security.cookie-auth", name = "authentication", havingValue = "true")
    public SecurityBuilderCustomizer cookieSecurityCustomizer(
            CookieAuthenticationSuccessHandler successHandler,
            CookieAuthenticationFailureHandler failureHandler,
            CookieLogoutHandler cookieLogoutHandler,
            CookieLogoutSuccessHandler cookieLogoutSuccessHandler,
            UsernameLoginProperties usernameLoginProperties,
            CookieAuthProperties cookieAuthProperties,
            ObjectProvider<ObjectMapper> objectMapperProvider,
            ObjectProvider<AuthenticationManager> authenticationManagerProvider) {

        return http -> {
            ObjectMapper objectMapper = objectMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
            AuthenticationManager authenticationManager = authenticationManagerProvider.getIfAvailable();
            if (authenticationManager == null) {
                throw new IllegalStateException(
                        "AuthenticationManager is required for Cookie authentication. " +
                        "Ensure WebSecurityAutoConfiguration is active.");
            }

            // ===== Cookie 登录过滤器 =====
            CookieLoginFilter loginFilter = new CookieLoginFilter(objectMapper);
            LoginProperties login = cookieAuthProperties.getLogin();
            loginFilter.setRequiresAuthenticationRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(login.getMethod(), login.getLoginPath()));
            loginFilter.setUsernameParameter(usernameLoginProperties.getUsernameParameter());
            loginFilter.setPasswordParameter(usernameLoginProperties.getPasswordParameter());
            loginFilter.setAuthenticationSuccessHandler(successHandler);
            loginFilter.setAuthenticationFailureHandler(failureHandler);
            loginFilter.setAuthenticationManager(authenticationManager);



            // ===== Cookie 登出过滤器 =====
            LogoutFilter logoutFilter = new LogoutFilter(cookieLogoutSuccessHandler, cookieLogoutHandler);
            logoutFilter.setLogoutRequestMatcher(
                    PathPatternRequestMatcher.withDefaults().matcher(cookieAuthProperties.getLogout().getMethod(), cookieAuthProperties.getLogout().getLogoutPath())
            );

            http
                    .addFilterAt(loginFilter, UsernamePasswordAuthenticationFilter.class)
                    .addFilterBefore(logoutFilter, LogoutFilter.class);
        };
    }



    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(
            name = "org.springdoc.core.customizers.OpenApiCustomizer"
    )
    static class SpringDocConfiguration {


        @Bean("cookieLoginApiCustomizer")
        public OpenApiCustomizer loginApiCustomizer(UsernameLoginProperties usernameLoginProperties, CookieAuthProperties cookieAuthProperties) {
            return openApi -> {

                List<Tag> tags = openApi.getTags();
                if (tags == null || tags.stream().noneMatch(t -> "Login".equals(t.getName()))) {
                    openApi.addTagsItem(new Tag()
                            .name("login")
                            .description("认证接口"));
                }

                Schema<?> loginRequest = new ObjectSchema()
                        .addProperty(usernameLoginProperties.getUsernameParameter(), new StringSchema())
                        .addProperty(usernameLoginProperties.getPasswordParameter(), new StringSchema());

                Operation operation = new Operation()
                        .summary("cookie用户登录")
                        .description("通过用户名密码登录，创建 Session 并写入 Cookie")
                        .tags(java.util.List.of("login"))
                        .requestBody(new RequestBody()
                                .required(true)
                                .content(new Content()
                                        .addMediaType(
                                                org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                                                new MediaType().schema(loginRequest)
                                        )
                                ))
                        .responses(new ApiResponses()
                                .addApiResponse("200",
                                        new ApiResponse()
                                                .description("登录成功"))
                                .addApiResponse("401",
                                        new ApiResponse()
                                                .description("用户名或密码错误")));

                PathItem pathItem = new PathItem()
                        .post(operation);

                openApi.path(cookieAuthProperties.getLogin().getLoginPath(), pathItem);

                operation = new Operation()
                        .summary("cookie用户登出")
                        .description("登出当前用户，清除 Session 和 Cookie")
                        .tags(java.util.List.of("logout"))
                        .responses(new ApiResponses()
                                .addApiResponse("200",
                                        new ApiResponse()
                                                .description("登出成功"))
                                .addApiResponse("401",
                                        new ApiResponse()
                                                .description("未登录或 Session 已过期")));

                pathItem = new PathItem()
                        .post(operation);

                openApi.path(cookieAuthProperties.getLogout().getLogoutPath(), pathItem);
            };
        }

    }
}
