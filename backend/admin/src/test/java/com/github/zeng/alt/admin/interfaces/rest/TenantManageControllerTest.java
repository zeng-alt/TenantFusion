package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminSecurityExceptionAdvice;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantDatabaseTemplate;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import com.github.zeng.alt.admin.query.service.TenantManageServiceImpl;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 租户管理的 HTTP 拒绝、请求校验与分页契约。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantManageControllerTest {
    private final TenantManageRepository repository = mock(TenantManageRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        final var service = new TenantManageServiceImpl(
                repository, mock(TenantRoutingRegistry.class), mock(TenantConnectionTemplate.class),
                mock(TenantDatabaseTemplate.class), new PlatformTenantHelper()
        );
        mvc = MockMvcBuilders.standaloneSetup(new TenantManageController(service))
                .setControllerAdvice(new AdminSecurityExceptionAdvice()).build();
    }

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void deniesAllEndpointsEvenForAnotherTenantAdministrator() throws Exception {
        authenticate("t001", "1");
        mvc.perform(get("/v1/tenant")).andExpect(status().isForbidden());
        mvc.perform(post("/v1/tenant").contentType(MediaType.APPLICATION_JSON).content("""
                {"tenantId":"tenant_new","tenantName":"新租户","enabled":true,
                 "sourceId":"primary","databaseName":"business","isolationMode":"ROW"}
                """)).andExpect(status().isForbidden());
        mvc.perform(patch("/v1/tenant/t001").contentType(MediaType.APPLICATION_JSON).content("""
                {"tenantName":"租户","enabled":false}
                """)).andExpect(status().isForbidden());
        mvc.perform(delete("/v1/tenant/t001")).andExpect(status().isForbidden());
        verifyNoInteractions(repository);
    }

    @Test
    void validatesCommandsAndReturnsExistingPageEnvelope() throws Exception {
        authenticate("master", "1");
        mvc.perform(post("/v1/tenant").contentType(MediaType.APPLICATION_JSON).content("""
                {"tenantId":"../master","tenantName":" ","enabled":true}
                """)).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/tenant").param("pageSize", "101")).andExpect(status().isBadRequest());
        when(repository.page(any(TenantPageQuery.class))).thenReturn(Page.empty());
        mvc.perform(get("/v1/tenant")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.pageData").isArray())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    private void authenticate(String tenant, String id) {
        final var user = SecurityUser.builder().id(id).username("admin").tenant(tenant).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }
}
