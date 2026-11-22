package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminSecurityExceptionAdvice;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantCredentialTemplate;
import com.github.zeng.alt.admin.query.service.TenantDataSourceServiceImpl;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据源管理和连接测试的全部 HTTP 入口都执行平台身份校验。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantDataSourceControllerTest {
    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void rejectsEveryEndpointForOtherMasterUsers() throws Exception {
        final var repository = mock(TenantDataSourceRepository.class);
        final var service = new TenantDataSourceServiceImpl(repository, mock(TenantCredentialTemplate.class),
                mock(TenantConnectionTemplate.class), new PlatformTenantHelper());
        final var mvc = MockMvcBuilders.standaloneSetup(new TenantDataSourceController(service))
                .setControllerAdvice(new AdminSecurityExceptionAdvice()).build();
        final var user = SecurityUser.builder().id("2").username("admin2").tenant("master").build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        final String command = """
                {"sourceName":"连接","dbType":"H2","jdbcUrl":"jdbc:h2:mem:denied",
                 "username":"sa","password":"test-only","enabled":true}
                """;
        mvc.perform(get("/v1/tenant-datasource")).andExpect(status().isForbidden());
        mvc.perform(post("/v1/tenant-datasource").contentType(MediaType.APPLICATION_JSON).content(command))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/v1/tenant-datasource/source").contentType(MediaType.APPLICATION_JSON).content(command))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/v1/tenant-datasource/source")).andExpect(status().isForbidden());
        mvc.perform(get("/v1/tenant-datasource/source/databases")).andExpect(status().isForbidden());
        mvc.perform(post("/v1/tenant-datasource/test").contentType(MediaType.APPLICATION_JSON).content(command))
                .andExpect(status().isForbidden());
        verifyNoInteractions(repository);
    }
}
