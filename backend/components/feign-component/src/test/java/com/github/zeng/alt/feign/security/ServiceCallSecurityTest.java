package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.storage.CacheStringOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

/**
 * ServiceCallSecurityTest 的调用协议与安全边界回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallSecurityTest {
    private final Instant now = Instant.parse("2026-11-23T13:00:00Z");
    private final Map<String, String> cache = new HashMap<>();
    private final ServiceCallProperties properties = new ServiceCallProperties();
    private StorageUserTicketTemplate tickets;
    private ServiceCallPolicy policy;
    private ServiceCallAuthenticationFilter filter;
    private CacheStringOperations strings;
    private com.github.zeng.alt.feign.api.ServiceCredentialTemplate credentials;
    private com.github.zeng.alt.feign.api.ServiceCredentialDto profile;

    @BeforeEach
    void setup() {
        profile = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", ServiceCredentialHelper.hash("test-key"),
                true, Set.of("config:read", "order:read"), Map.of());
        credentials = mock(com.github.zeng.alt.feign.api.ServiceCredentialTemplate.class);
        when(credentials.getDetail(anyString())).thenAnswer(call -> io.vavr.control.Either.right(
                Option.of("workflow".equals(call.getArgument(0)) ? profile : null)));
        final var storage = mock(StorageTemplate.class);
        strings = mock(CacheStringOperations.class);
        when(storage.opsForString()).thenReturn(strings);
        when(strings.hasKey(anyString())).thenAnswer(call -> cache.containsKey(call.getArgument(0)));
        when(strings.get(anyString(), eq(String.class))).thenAnswer(call -> cache.get(call.getArgument(0)));
        doAnswer(call -> { cache.put(call.getArgument(0), call.getArgument(1)); return null; })
                .when(strings).set(anyString(), any(), any(Duration.class));
        tickets = new StorageUserTicketTemplate(properties, storage, JsonMapper.builder().build(), Clock.fixed(now, ZoneOffset.UTC));
        final var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("tickets", tickets);
        policy = new ServiceCallPolicy(List.of(
                new ServiceCallRule(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/config"), ServiceCallMode.SERVICE, "config:read"),
                new ServiceCallRule(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/orders"), ServiceCallMode.USER, "order:read")),
                beans.getBeanProvider(org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping.class));
        filter = new ServiceCallAuthenticationFilter(new ServiceCallAuthenticationResolver(credentials, policy, beans.getBeanProvider(UserTicketService.class), environment()),
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AccessDeniedHandlerImpl());
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext(); TenantContextHolder.clear();
    }

    @Test
    void serviceHasNoUserAndCannotAccessUserOrUnregisteredEndpoints() throws Exception {
        final var response = new MockHttpServletResponse();
        filter.doFilter(request("/config", "SERVICE"), response, (req, res) -> {
            assertThat(UserContextHolder.getId()).isNull();
            assertThat(UserContextHolder.getAuthentication()).isInstanceOf(ServiceCallAuthentication.class);
            assertThat(new ServiceCallAuthorizationManager(policy).authorize(UserContextHolder::getAuthentication,
                    new org.springframework.security.web.access.intercept.RequestAuthorizationContext((jakarta.servlet.http.HttpServletRequest) req)).isGranted()).isTrue();
        });
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(denied("/orders", "SERVICE")).isEqualTo(403);
        assertThat(denied("/admin", "SERVICE")).isEqualTo(403);
    }

    @Test
    void delegatedUserRestoresIdentityRoleDepartmentAndWorkingTenantThenCleansUp() throws Exception {
        final String ticket = issue();
        final var previous = SecurityContextHolder.getContext();
        TenantContextHolder.setTenantId("previous"); TenantContextHolder.setDatabase("previous-db");
        final var request = request("/orders", "USER"); request.addHeader(ServiceCallHeaders.TICKET, ticket);
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            assertThat(UserContextHolder.getId()).isEqualTo("7");
            assertThat(UserContextHolder.getCurrentRole()).isEqualTo("operator");
            assertThat(UserContextHolder.getSecurityUser().getTenant()).isEqualTo("master");
            assertThat(UserContextHolder.getSecurityUser().getIdentityDepartmentId()).isEqualTo(42L);
            assertThat(TenantContextHolder.getTenantId()).isEqualTo("shop");
            assertThat(TenantContextHolder.getDatabase()).isNull();
            final var call = (ServiceCallAuthentication) UserContextHolder.getAuthentication();
            assertThat(call.getClientId()).isEqualTo("workflow");
            assertThat(tickets.getUserTicket().get()).isEqualTo(ticket);
            assertThat(new ServiceCallAuthorizationManager(policy).authorize(UserContextHolder::getAuthentication,
                    new org.springframework.security.web.access.intercept.RequestAuthorizationContext(request)).isGranted()).isFalse();
        });
        assertThat(SecurityContextHolder.getContext()).isSameAs(previous);
        assertThat(TenantContextHolder.getTenantId()).isEqualTo("previous");
        assertThat(TenantContextHolder.getDatabase()).isEqualTo("previous-db");
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "expired", "revoked", "corrupt"})
    void rejectsUnusableTicketWithoutFallingBackToUserJwt(String reason) throws Exception {
        final String ticket = issue();
        if (reason.equals("revoked")) { cache.remove("jwt:session"); }
        if (reason.equals("corrupt")) { cache.put(properties.getTicketPrefix() + ticket, "invalid-json"); }
        if (reason.equals("expired")) { tickets = expiredStore(); }
        final var beans = new DefaultListableBeanFactory(); beans.registerSingleton("tickets", tickets);
        final var testFilter = new ServiceCallAuthenticationFilter(new ServiceCallAuthenticationResolver(credentials, policy, beans.getBeanProvider(UserTicketService.class), environment()),
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AccessDeniedHandlerImpl());
        final var request = request("/orders", "USER");
        request.addHeader("Authorization", "Bearer externally-valid-or-invalid");
        if (!reason.equals("missing")) { request.addHeader(ServiceCallHeaders.TICKET, ticket); }
        final var response = new MockHttpServletResponse();
        testFilter.doFilter(request, response, (req, res) -> fail("Invalid tickets must not enter the normal JWT chain"));
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void rejectsInvalidKeyTargetModeAndPartialHeaders() throws Exception {
        for (final String header : List.of(ServiceCallHeaders.KEY, ServiceCallHeaders.TARGET, ServiceCallHeaders.MODE)) {
            final var request = request("/config", "SERVICE"); request.removeHeader(header); request.addHeader(header, "wrong");
            final var response = new MockHttpServletResponse();
            filter.doFilter(request, response, (req, res) -> fail("Invalid credentials"));
            assertThat(response.getStatus()).isEqualTo(401);
        }
        final var request = new MockHttpServletRequest("GET", "/config"); request.addHeader(ServiceCallHeaders.TICKET, "forged");
        final var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> fail("Partial protocol cannot fall back"));
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void onlyVerifiedEntryCanIssueAndTtlIsBoundedByOriginalAccessToken() {
        final var auth = UsernamePasswordAuthenticationToken.authenticated(user(), null, user().getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
        assertThat(tickets.getUserTicket().isLeft()).isTrue();
        auth.setDetails(new VerifiedUserSession("jwt:session", now.plusSeconds(10)));
        cache.put("jwt:session", "active");
        final String ticket = tickets.getUserTicket().get();
        assertThat(tickets.resolve(ticket).get().expiresAt()).isEqualTo(now.plusSeconds(10));
        verify(strings).set(anyString(), any(), eq(Duration.ofSeconds(10)));
        auth.setDetails(null);
        assertThat(tickets.getUserTicket().isLeft()).isTrue();
    }

    @Test
    void disabledAndRotatedCentralCredentialsCannotAuthenticate() throws Exception {
        profile = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", profile.credentialHash(), false,
                profile.scopes(), profile.resources());
        assertThat(denied("/config", "SERVICE")).isEqualTo(401);
        profile = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", ServiceCredentialHelper.hash("new-key"), true,
                profile.scopes(), profile.resources());
        assertThat(denied("/config", "SERVICE")).isEqualTo(401);
        final var request = request("/config", "SERVICE"); request.removeHeader(ServiceCallHeaders.KEY);
        request.addHeader(ServiceCallHeaders.KEY, "new-key");
        final var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> assertThat(UserContextHolder.getAuthentication()).isNotNull());
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void normalExternalRequestsAreLeftToExistingAuthentication() throws Exception {
        final var called = new java.util.concurrent.atomic.AtomicBoolean();
        filter.doFilter(new MockHttpServletRequest("GET", "/orders"), new MockHttpServletResponse(), (req, res) -> called.set(true));
        assertThat(called.get()).isTrue();
    }

    private StorageUserTicketTemplate expiredStore() {
        final var storage = mock(StorageTemplate.class); when(storage.opsForString()).thenReturn(strings);
        return new StorageUserTicketTemplate(properties, storage, JsonMapper.builder().build(), Clock.fixed(now.plusSeconds(61), ZoneOffset.UTC));
    }

    private String issue() {
        final var auth = UsernamePasswordAuthenticationToken.authenticated(user(), null, user().getAuthorities());
        auth.setDetails(new VerifiedUserSession("jwt:session", now.plusSeconds(600)));
        SecurityContextHolder.getContext().setAuthentication(auth); cache.put("jwt:session", "active");
        final String ticket = tickets.getUserTicket().get(); SecurityContextHolder.clearContext(); return ticket;
    }

    private SecurityUser user() {
        final var user = SecurityUser.builder().id("7").username("operator").tenant("master")
                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("operator"))
                .currentRole(new org.springframework.security.core.authority.SimpleGrantedAuthority("operator")).build();
        user.setActiveTenant("shop"); user.setIdentityDepartment(42L); return user;
    }

    private int denied(String path, String mode) throws Exception {
        final var response = new MockHttpServletResponse();
        filter.doFilter(request(path, mode), response, (req, res) -> fail("Expected denial")); return response.getStatus();
    }

    private org.springframework.mock.env.MockEnvironment environment() {
        return new org.springframework.mock.env.MockEnvironment().withProperty("spring.application.name", "admin");
    }

    private MockHttpServletRequest request(String path, String mode) {
        final var request = new MockHttpServletRequest("GET", path); request.setServletPath(path);
        request.addHeader(ServiceCallHeaders.CLIENT, "workflow"); request.addHeader(ServiceCallHeaders.KEY, "test-key");
        request.addHeader(ServiceCallHeaders.TARGET, "admin"); request.addHeader(ServiceCallHeaders.MODE, mode);
        return request;
    }
}
