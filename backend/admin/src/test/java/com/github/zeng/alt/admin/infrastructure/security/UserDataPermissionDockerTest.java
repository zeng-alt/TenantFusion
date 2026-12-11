package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.UserTicketTemplate;
import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.domain.model.UserDataPermission;
import com.github.zeng.alt.admin.domain.model.UserQuery;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.time.Duration;
import java.time.Instant;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.github.zeng.alt.admin.AdminApplication;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.jwt.JwtStorage;
import com.github.zeng.alt.security.jwt.JwtTokenProvider;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 隔离 PostgreSQL/Redis 上验证用户数据权限的真实 HTTP、认证和数据库查询链。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Tag("docker")
@EnabledIfEnvironmentVariable(named = "SECURITY_DOCKER_TESTS", matches = "true")
class UserDataPermissionDockerTest {
    private static final String SERVICE_CREDENTIAL = "data-permission-test-only";
    private static final String REMOTE_SERVICE = "workflow-scope-test";
    private static final String SCOPE_URL =
            "/internal/data-permissions/scope?tenant=master&resource=workflow&permission=workflow%3Alist";
    private static ServletWebServerApplicationContext context;
    private static JdbcTemplate jdbc;
    private static String address;
    private static final List<String> ROLES = List.of(
            "DP_SELF", "DP_DEPT", "DP_TREE", "DP_SET", "DP_ALL", "DP_EMPTY", "DP_DENIED");
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    @BeforeAll
    static void startApplication() {
        final String pg = "jdbc:postgresql://127.0.0.1:" + System.getenv("SECURITY_TEST_PG_PORT") + "/";
        final Map<String, String> properties = Map.ofEntries(
                Map.entry("spring.profiles.active", "prod"),
                Map.entry("server.port", "0"),
                Map.entry("spring.datasource.url", pg + "security_test"),
                Map.entry("spring.datasource.username", "postgres"),
                Map.entry("spring.datasource.password", "test-only"),
                Map.entry("spring.liquibase.enabled", "true"),
                Map.entry("spring.liquibase.contexts", "security-review"),
                Map.entry("spring.data.redis.host", "127.0.0.1"),
                Map.entry("spring.data.redis.port", System.getenv("SECURITY_TEST_REDIS_PORT")),
                Map.entry("spring.data.redis.database", "0"),
                Map.entry("alt.tenant.store.url", pg + "security_tenants"),
                Map.entry("alt.tenant.store.username", "postgres"),
                Map.entry("alt.tenant.store.password", "test-only"),
                Map.entry("alt.tenant.liquibase.enabled", "false"),
                Map.entry("security.jwt-auth.base64-secret", secret(192)),
                Map.entry("security.jwt-auth.base64-secret-refresh", secret(384)),
                Map.entry("security.captcha-auth.validation", "false"),
                Map.entry("security.rbac.client.enabled", "true"),
                Map.entry("feign.service.shared-credential", SERVICE_CREDENTIAL),
                Map.entry("oss.s3.endpoint", Path.of(System.getProperty("java.io.tmpdir"),
                        "tenantfusion-security-review-oss").toUri().toString()));
        context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(AdminApplication.class)
                .run(properties.entrySet().stream().map(e -> "--" + e.getKey() + "=" + e.getValue())
                        .toArray(String[]::new));
        address = "http://127.0.0.1:" + context.getWebServer().getPort();
        jdbc = new JdbcTemplate(context.getBean("dataSource", DataSource.class));
    }


    @BeforeEach
    void seed() {
        new UserDataPermissionTestHelper(jdbc, context.getBean(RbacResourceService.class)).seed();
        context.getBean(DataPermissionCache.class).invalidateService("master", "admin-application");
        context.getBean(AbacAuthorizationCache.class).invalidateService("master", "admin-application");
    }

    @AfterAll
    static void close() {
        if (context != null) {
            context.close();
        }
    }

    @ParameterizedTest
    @CsvSource({"DP_SELF,1,810001", "DP_DEPT,2,810001", "DP_TREE,3,810001", "DP_SET,1,810004", "DP_ALL,4,810001"})
    void shouldScopePaginationAndTotalsForCurrentRole(String role, int total, long first) throws Exception {
        final var response = send("GET", "/v1/user?username=dp-&sort=userId&order=asc&pageSize=1", token(role), "");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        final var page = json(response).path("data");
        assertThat(page.path("total").asInt()).isEqualTo(total);
        assertThat(page.path("pageData").size()).isEqualTo(1);
        assertThat(page.path("pageData").get(0).path("userId").asLong()).isEqualTo(first);
        assertThat(response.body()).doesNotContain("password", "dp-foreign");
    }

    @Test
    void shouldUseAnnotationForUserListAndKeepAliasSortingOnTheSecondPage() throws Exception {
        final var declaration = JpaUserQueryRepository.class.getMethod("page", UserQuery.class, Pageable.class)
                .getAnnotation(DataPermission.class);
        assertThat(declaration.resource()).isEqualTo(User.class);
        assertThat(declaration.permission()).isEqualTo(UserDataPermission.LIST);
        assertThat(declaration.applyFilter()).isTrue();

        final var response = send("GET", "/v1/user?username=dp-&deptId=830010&enabled=true&sort=id"
                + "&order=asc&pageNo=2&pageSize=1", token("DP_DEPT"), "");
        assertThat(response.statusCode()).isEqualTo(200);
        final var page = json(response).path("data");
        assertThat(page.path("total").asInt()).isEqualTo(2);
        assertThat(page.path("pageData").size()).isEqualTo(1);
        assertThat(page.path("pageData").get(0).path("userId").asLong()).isEqualTo(810002L);
    }

    @Test
    void shouldProtectDetailAndBothInfoLookupKeys() throws Exception {
        final String access = token("DP_SELF");
        final var detail = send("GET", "/v1/user/810001", access, "");
        assertThat(detail.statusCode()).isEqualTo(200);
        final var user = json(detail).path("data");
        assertThat(user.path("userId").asLong()).isEqualTo(810001L);
        assertThat(user.path("tenantBy").asText()).isEqualTo("master");
        assertThat(detail.body()).doesNotContain("\"password\"", "\"userRoles\"");
        assertThat(send("GET", "/v1/user/810003", access, "").statusCode()).isEqualTo(404);
        assertThat(send("GET", "/v1/user/810005", access, "").statusCode()).isEqualTo(404);
        assertThat(send("GET", "/v1/user/info?userId=810001", access, "").body()).contains("dp-reader");
        final var info = send("GET", "/v1/user/info?username=dp-reader", access, "");
        assertThat(info.statusCode()).as(info.body()).isEqualTo(200);
        assertThat(json(info).path("data").path("deptName").asText()).isEqualTo("dp-root");
        assertThat(send("GET", "/v1/user/info?username=dp-child", access, "").body()).doesNotContain("dp-child");
    }

    @Test
    void shouldRequireAnIndependentRoleGrantForAbacMethods() throws Exception {
        final String access = token("DP_SELF");
        final String administrator = adminToken();
        final String grants = "/v1/abac/role-grants?permission=user%3Ainfo";
        assertThat(send("GET", "/v1/user/info?userId=810001", access, "").statusCode()).isEqualTo(200);
        assertThat(send("GET", grants, administrator, "").body()).contains("DP_SELF");
        assertThat(send("PUT", grants, administrator, "{\"roleCodes\":[]}").statusCode()).isEqualTo(200);
        assertThat(send("GET", "/v1/user/info?userId=810001", access, "").statusCode()).isEqualTo(403);
        assertThat(send("GET", "/v1/user?username=dp-", access, "").statusCode()).isEqualTo(200);
        assertThat(send("PUT", grants, administrator, "{\"roleCodes\":[\"DP_SELF\"]}").statusCode()).isEqualTo(200);
        assertThat(send("GET", "/v1/user/info?userId=810001", access, "").statusCode()).isEqualTo(200);
    }

    @Test
    void shouldRejectDuplicateDataRulesWhenCreatingOrChangingRole() throws Exception {
        final String administrator = adminToken();
        final String endpoint = "/v1/data-permissions";
        final String self = """
                {"permission":"user:list","roleCode":"DP_SELF","scope":"SELF","departmentIds":[],"enabled":true}
                """;
        final var duplicate = send("POST", endpoint, administrator, self);
        assertThat(json(duplicate).path("code").asInt()).isEqualTo(600);
        assertThat(duplicate.body()).contains("该角色在此查询权限下已配置规则");

        assertThat(json(send("PUT", endpoint + "/870000", administrator, self)).path("code").asInt()).isEqualTo(200);
        final var conflictingEdit = send("PUT", endpoint + "/870000", administrator, self.replace("DP_SELF", "DP_DEPT"));
        assertThat(json(conflictingEdit).path("code").asInt()).isEqualTo(600);
        assertThat(conflictingEdit.body()).contains("该角色在此查询权限下已配置规则");
    }

    @Test
    void shouldSaveOnlyOneRuleForConcurrentCreates() throws Exception {
        final var request = HttpRequest.newBuilder(URI.create(address + "/v1/data-permissions"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + adminToken())
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"permission":"user:list","roleCode":"DP_EMPTY","scope":"SELF","departmentIds":[],"enabled":true}
                        """))
                .build();
        final var first = CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        final var second = CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString());

        assertThat(List.of(json(first.get()).path("code").asInt(), json(second.get()).path("code").asInt()))
                .containsExactlyInAnyOrder(200, 600);
    }

    @Test
    void shouldSaveDataScopeAndUnifiedRoleGrantTogether() throws Exception {
        final String access = token("DP_EMPTY");
        final String administrator = adminToken();
        final var saved = send("POST", "/v1/data-permissions", administrator, """
                {"permission":"user:list","roleCode":"DP_EMPTY","scope":"DEPT","departmentIds":[],"enabled":true}
                """);
        assertThat(json(saved).path("code").asInt()).isEqualTo(200);
        final var httpPermissionIds = jdbc.queryForList("""
                select assignment.permission_id from main_role_permission assignment
                join main_permission permission on permission.permission_id = assignment.permission_id
                where assignment.role_id = 840006 and permission.resource_type = 'HTTP' and assignment.is_deleted = false
                """, Long.class);
        final String roleEdit = context.getBean(ObjectMapper.class).writeValueAsString(Map.of("permissionIds", httpPermissionIds));
        assertThat(json(send("PATCH", "/v1/role/840006", administrator, roleEdit)).path("code").asInt()).isEqualTo(200);
        assertThat(json(send("GET", "/v1/user?username=dp-", access, "")).path("data").path("total").asInt())
                .isEqualTo(2);
        assertThat(json(send("POST", "/v1/data-permissions/search", administrator, """
                {"permission":"user:list","roleCode":"DP_EMPTY","pageNo":1,"pageSize":10}
                """)).path("data").path("total").asInt()).isEqualTo(1);
        final Long grantId = jdbc.queryForObject("""
                select grant_row.role_permission_id from main_role_permission grant_row
                join main_permission permission on permission.permission_id = grant_row.permission_id
                where grant_row.role_id = 840006 and grant_row.is_deleted = false and permission.resource_type = 'DATA'
                  and permission.tenant_by = 'master' and permission.service_id = 'admin-application'
                  and permission.code = 'user:list'
                """, Long.class);
        TenantContextHolder.setTenantId("master");
        try {
            context.getBean(RolePermissionRepository.class).deleteById(grantId);
        } finally {
            TenantContextHolder.clear();
        }
        assertThat(json(send("GET", "/v1/user?username=dp-", access, "")).path("data").path("total").asInt())
                .isZero();
    }

    @Test
    void shouldNotTreatTheSameAbacCodeAsAnHttpGrant() throws Exception {
        final String administrator = adminToken();
        final var grant = send("PUT", "/v1/abac/role-grants?permission=user%3Aupdate", administrator,
                "{\"roleCodes\":[\"DP_SELF\"]}");
        assertThat(json(grant).path("code").asInt()).isEqualTo(200);
        assertThat(send("PATCH", "/v1/user/810003", token("DP_SELF"), "{}").statusCode()).isEqualTo(403);
    }

    @Test
    void resolvesRemoteScopeFromItsOwnDefinitionAndTheVerifiedUser() throws Exception {
        final String administrator = adminToken();
        final String ticket = delegationTicket();
        final var registered = internal("PUT", "/internal/data-permissions/definitions", ServiceCallMode.SERVICE, "", """
                {"definitions":[{"code":"workflow:list","name":"工作流列表","resource":"workflow"}]}
                """);
        assertThat(registered.statusCode()).isEqualTo(200);
        final var saved = send("POST", "/v1/data-permissions", administrator, """
                {"serviceId":"workflow-scope-test","permission":"workflow:list","roleCode":"DP_DEPT",
                 "scope":"DEPT","departmentIds":[],"enabled":true}
                """);
        assertThat(json(saved).path("code").asInt()).isEqualTo(200);
        final var response = internal("GET", SCOPE_URL, ServiceCallMode.USER, ticket, "");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        final var scope = json(response).path("scope");
        assertThat(scope.path("userId").asText()).isEqualTo("810001");
        assertThat(scope.path("tenant").asText()).isEqualTo("master");
        assertThat(scope.path("all").asBoolean()).isFalse();
        assertThat(scope.path("departmentIds").get(0).asLong()).isEqualTo(830010L);
        assertThat(internal("GET", SCOPE_URL, ServiceCallMode.SERVICE, "", "").statusCode()).isEqualTo(403);
        assertThat(send("GET", SCOPE_URL, administrator, "").statusCode()).isEqualTo(403);
        assertThat(internal("GET", SCOPE_URL.replace("tenant=master", "tenant=t002"),
                ServiceCallMode.USER, ticket, "").statusCode()).isEqualTo(403);
        assertThat(internal("PUT", "/internal/data-permissions/definitions", ServiceCallMode.SERVICE, "",
                "{\"definitions\":[]}").statusCode()).isEqualTo(200);
        assertThat(internal("GET", SCOPE_URL, ServiceCallMode.USER, ticket, "").statusCode()).isEqualTo(403);
    }

    @Test
    void shouldReturnEmptyWithoutScopeAndDenyWithoutBasePermission() throws Exception {
        final var empty = send("GET", "/v1/user", token("DP_EMPTY"), "");
        assertThat(empty.statusCode()).isEqualTo(200);
        assertThat(json(empty).path("data").path("total").asLong()).isZero();
        assertThat(json(empty).path("data").path("pageSize").asInt()).isEqualTo(20);
        assertThat(send("GET", "/v1/user", token("DP_DENIED"), "").statusCode()).isEqualTo(403);
        assertThat(send("GET", "/v1/role", token("DP_EMPTY"), "").statusCode()).isEqualTo(200);
    }

    @Test
    void shouldIntersectAdvancedSearchAndIgnoreOtherTenantRules() throws Exception {
        jdbc.update("""
                insert into main_data_permission
                  (data_permission_id, tenant_by, permission_id, role_code, scope_type, is_enabled)
                select 879999, 't002', permission_id, 'DP_DEPT', 'ALL', true from main_permission
                where tenant_by='master' and service_id='admin-application'
                  and resource_type='DATA' and code='user:search'
                """);
        final var response = send("POST", "/v1/user/search", token("DP_DEPT"),
                """
                {"filter":{"operator":"and","filters":[
                  {"operator":"contains","key":"username","value":"dp-"}]},
                 "options":{"pageSize":1,"pageOffset":0}}
                """);
        assertThat(response.statusCode()).isEqualTo(200);
        final var page = json(response).path("data");
        assertThat(page.path("total").asInt()).isEqualTo(2);
        assertThat(page.path("pageData").size()).isEqualTo(1);
        assertThat(page.path("pageData").get(0).path("username").asText()).isIn("dp-reader", "dp-peer");
    }

    @Test
    void shouldCacheRulesAndInvalidateBothRolesWhenMovingARule() throws Exception {
        final String self = token("DP_SELF");
        final String empty = token("DP_EMPTY");
        final String administrator = adminToken();
        final String list = "/v1/user?username=dp-";
        final String rule = "/v1/data-permissions/870000";
        assertThat(json(send("GET", list, self, "")).path("data").path("total").asInt()).isEqualTo(1);
        assertThat(json(send("GET", list, empty, "")).path("data").path("total").asInt()).isZero();

        jdbc.update("update main_data_permission set scope_type='ALL' where data_permission_id=870000");
        assertThat(json(send("GET", list, self, "")).path("data").path("total").asInt()).isEqualTo(1);

        final var moved = send("PUT", rule, administrator, """
                {"permission":"user:list","roleCode":"DP_EMPTY","scope":"DEPT","departmentIds":[],"enabled":true}
                """);
        assertThat(json(moved).path("code").asInt()).isEqualTo(200);
        assertThat(json(send("GET", list, self, "")).path("data").path("total").asInt()).isZero();
        assertThat(json(send("GET", list, empty, "")).path("data").path("total").asInt()).isEqualTo(2);

        assertThat(json(send("DELETE", rule, administrator, "")).path("code").asInt()).isEqualTo(200);
        assertThat(json(send("GET", list, empty, "")).path("data").path("total").asInt()).isZero();
    }

    @Test
    void shouldInvalidateRoleRulesWhenDisablingAndReenablingTheRole() throws Exception {
        final String administrator = adminToken();
        final String access = token("DP_SELF");
        final String list = "/v1/user?username=dp-";
        final String role = "/v1/role/840001";
        final var cache = context.getBean(DataPermissionCache.class);
        assertThat(json(send("GET", list, access, "")).path("data").path("total").asInt()).isEqualTo(1);
        new TransactionTemplate(context.getBean(PlatformTransactionManager.class)).executeWithoutResult(status -> {
            cache.invalidateRole("master", "DP_SELF");
            status.setRollbackOnly();
        });
        assertThat(cache.permission("master", "admin-application", "user:list")
                .rules(Set.of("DP_SELF"), requested -> Map.of())).hasSize(1);
        try {
            assertThat(json(send("PATCH", role, administrator, "{\"enabled\":false}")).path("code").asInt())
                    .isEqualTo(200);
            assertThat(cache.permission("master", "admin-application", "user:list")
                    .rules(Set.of("DP_SELF"), requested -> Map.of())).isEmpty();
        } finally {
            assertThat(json(send("PATCH", role, administrator, "{\"enabled\":true}")).path("code").asInt())
                    .isEqualTo(200);
        }
        assertThat(json(send("GET", list, access, "")).path("data").path("total").asInt()).isEqualTo(1);
    }

    @Test
    void shouldIgnoreSameCodeAbacPermissionForDataOnlyUserList() throws Exception {
        jdbc.update("""
                insert into main_permission
                  (permission_id, resource_type, code, name, service_id, tenant_by, is_enabled, is_deleted, requires_policy)
                values (890002, 'ABAC', 'user:list', '列表方法权限', 'admin-application', 'master', true, false, true)
                """);
        try {
            final var response = send("GET", "/v1/user?username=dp-", token("DP_SELF"), "");
            assertThat(response.statusCode()).isEqualTo(200);
            final var page = json(response).path("data");
            assertThat(page.path("total").asInt()).isEqualTo(1);
            assertThat(page.path("pageData").get(0).path("userId").asLong()).isEqualTo(810001L);
        } finally {
            jdbc.update("delete from main_permission where permission_id = 890002");
        }
    }

    @Test
    void shouldApplyMethodPolicyAndDataScopeIndependentlyToUserInfo() throws Exception {
        final String access = token("DP_SELF");
        final String administrator = adminToken();
        final String refresh = "/v1/abac/policies/refresh?permission=user%3Ainfo";
        jdbc.update("""
                insert into main_policy_rule
                  (policy_rule_id, permission_id, condition, is_pre_auth, tenant_by, is_deleted)
                select 890001, permission_id, 'false', true, 'master', false from main_permission
                where tenant_by='master' and service_id='admin-application'
                  and resource_type='ABAC' and code='user:info'
                """);
        try {
            assertThat(send("POST", refresh, administrator, "").statusCode()).isEqualTo(200);
            assertThat(send("GET", "/v1/user/info?userId=810001", access, "").statusCode()).isEqualTo(403);

            jdbc.update("update main_policy_rule set condition = 'true' where policy_rule_id = 890001");
            assertThat(send("POST", refresh, administrator, "").statusCode()).isEqualTo(200);
            final var own = send("GET", "/v1/user/info?userId=810001", access, "");
            assertThat(own.statusCode()).isEqualTo(200);
            assertThat(own.body()).contains("dp-reader");
            final var outsideScope = send("GET", "/v1/user/info?userId=810002", access, "");
            assertThat(outsideScope.body()).contains("用户不存在").doesNotContain("dp-peer");
        } finally {
            jdbc.update("delete from main_policy_rule where policy_rule_id = 890001");
            assertThat(send("POST", refresh, administrator, "").statusCode()).isEqualTo(200);
        }
    }

    @Test
    void shouldRejectInvalidPaginationAndSensitiveFields() throws Exception {
        final String access = token("DP_SELF");
        assertThat(send("GET", "/v1/user?pageNo=0", access, "").statusCode()).isEqualTo(400);
        assertThat(send("GET", "/v1/user?pageSize=101", access, "").statusCode()).isEqualTo(400);
        assertThat(send("GET", "/v1/user?sort=password", access, "").statusCode()).isEqualTo(400);
        final var response = send("POST", "/v1/user/search", access, """
                {"filter":{"operator":"and","filters":[
                  {"operator":"eq","key":"password","value":"not-a-secret"}]},
                 "options":{"pageSize":10,"pageOffset":0}}
                """);
        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void shouldUseDefaultOrderAndAcceptOtherUserProperties() throws Exception {
        final String access = token("DP_DEPT");
        final var response = send("GET", "/v1/user?username=dp-&sort=id&order=sideways&pageSize=1", access, "");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("data")).isEqualTo(
                json(send("GET", "/v1/user?username=dp-&sort=id&order=desc&pageSize=1", access, "")).path("data"));
        assertThat(send("GET", "/v1/user?sort=email&pageSize=1", access, "").statusCode()).isEqualTo(200);
    }

    @Test
    void shouldNotWidenSearchThroughNestedOr() throws Exception {
        final var response = send("POST", "/v1/user/search", token("DP_SELF"), """
                {"filter":{"operator":"or","filters":[
                  {"operator":"eq","key":"deptId","value":"830030"},
                  {"operator":"eq","key":"username","value":"dp-foreign"}]},
                 "options":{"pageSize":10,"pageOffset":0}}
                """);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("data").path("total").asLong()).isZero();
    }

    @Test
    void shouldDefaultNewUserDepartmentFromJwtAndKeepExplicitDepartment() throws Exception {
        final String administrator = adminToken(830010L);
        final var defaulted = send("POST", "/v1/user", administrator,
                """
                {"username":"autofill-default-dept","password":"unused"}
                """);
        final var explicit = send("POST", "/v1/user", administrator,
                """
                {"username":"autofill-explicit-dept","password":"unused","deptId":830030}
                """);

        assertThat(defaulted.statusCode()).as(defaulted.body()).isEqualTo(200);
        assertThat(explicit.statusCode()).as(explicit.body()).isEqualTo(200);
        assertThat(jdbc.queryForList("""
                select dept_id from main_user
                where tenant_by = 'master' and username in ('autofill-default-dept', 'autofill-explicit-dept')
                order by username
                """, Long.class)).containsExactly(830010L, 830030L);
    }

    @Test
    void shouldKeepGeneratedUserReadsDisabledAndIntersectOrdinaryFilters() throws Exception {
        assertThat(com.github.zeng.alt.admin.infrastructure.repository.UserHandler.class.getMethods())
                .extracting(java.lang.reflect.Method::getName)
                .doesNotContain("list", "listAll", "detail", "search", "tree");
        final var response = send("GET", "/v1/user?deptId=830030&enabled=true&gender=M", token("DP_SELF"), "");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("data").path("total").asLong()).isZero();
    }

    private String token(String role) {
        return token(testUser(role));
    }

    private SecurityUser testUser(String role) {
        final var user = SecurityUser.withUsername("dp-reader").id("810001").tenant("master").password("unused")
                .roles(ROLES.stream().map(SimpleGrantedAuthority::new)
                        .map(a -> (org.springframework.security.core.GrantedAuthority) a).toList())
                .currentRole(new SimpleGrantedAuthority(role)).build();
        user.setIdentityDepartment(830010L);
        return user;
    }

    private String delegationTicket() {
        final var user = testUser("DP_DEPT");
        final String access = token(user);
        final var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
        authentication.setDetails(new VerifiedUserSession(
                context.getBean(JwtTokenProvider.class).getAccessCacheKey(access), Instant.now().plusSeconds(60)));
        TenantContextHolder.setTenantId("master");
        UserContextHolder.setAuthentication(authentication);
        try {
            return context.getBean(UserTicketTemplate.class).getUserTicket().get();
        } finally {
            UserContextHolder.clear();
            TenantContextHolder.clear();
        }
    }

    private String adminToken() {
        return adminToken(null);
    }

    private String adminToken(@Nullable Long departmentId) {
        jdbc.update("""
                insert into main_user (user_id, username, password, tenant_by, is_enabled, is_deleted)
                values (1, 'operation-test-admin', '{noop}unused', 'master', true, false)
                on conflict (user_id) do nothing
                """);
        final String username = jdbc.queryForObject("select username from main_user where user_id = 1", String.class);
        final var user = SecurityUser.withUsername(username).id("1").tenant("master").password("unused").build();
        user.setIdentityDepartment(departmentId);
        return token(user);
    }

    private String token(SecurityUser user) {
        final var provider = context.getBean(JwtTokenProvider.class);
        final String access = provider.createToken(user);
        context.getBean(JwtStorage.class).setAccessToken(provider.getAccessCacheKey(access), user.getUsername());
        return access;
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        final var request = HttpRequest.newBuilder(URI.create(address + path))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token).method(method, HttpRequest.BodyPublishers.ofString(body));
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> internal(String method, String path, ServiceCallMode mode, String ticket, String body)
            throws Exception {
        final var request = HttpRequest.newBuilder(URI.create(address + path))
                .header("Content-Type", "application/json")
                .header(ServiceCallHeaders.CLIENT, REMOTE_SERVICE)
                .header(ServiceCallHeaders.KEY, SERVICE_CREDENTIAL)
                .header(ServiceCallHeaders.TARGET, "admin-application")
                .header(ServiceCallHeaders.MODE, mode.name())
                .method(method, HttpRequest.BodyPublishers.ofString(body));
        if (!ticket.isEmpty()) {
            request.header(ServiceCallHeaders.TICKET, ticket);
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return context.getBean(ObjectMapper.class).readTree(response.body());
    }

    private static String secret(int length) {
        final byte[] bytes = new byte[length];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
