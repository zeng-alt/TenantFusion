package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCommandService;
import com.github.zeng.alt.admin.domain.command.AbacPolicyOrderCmd;
import com.github.zeng.alt.admin.domain.command.AbacRoleGrantCommandService;
import com.github.zeng.alt.admin.domain.model.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.api.dto.AbacPermissionCatalogQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import io.vavr.control.Either;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证既有授权路径上的分页、策略详情及兼容响应。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacWorkbenchControllerTest {
    private final AbacWorkbenchQueryService service = mock(AbacWorkbenchQueryService.class);
    private final AbacPolicyCommandService commands = mock(AbacPolicyCommandService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AbacController(service,
            commands, mock(AbacRoleGrantCommandService.class))).build();

    @Test
    void preservesTheListResponseAndBindsPermissionPagination() throws Exception {
        final var query = new AbacPermissionCatalogQuery("workflow", "更新", 1, 1);
        final var item = new AbacPermissionCatalogVO("user:update", "更新用户", "workflow", false);
        when(service.pagePermissions(query)).thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 1), 2));
        when(service.listPermissions()).thenReturn(List.of(new SecurityOperationVO(
                "user:update", "更新用户", "", List.of(), false, "admin")));

        mvc.perform(get("/v1/abac/permissions").param("serviceId", "workflow").param("keyword", "更新")
                        .param("pageNo", "1").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.pageData[0].serviceId").value("workflow"));
        mvc.perform(get("/v1/abac/permissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].serviceId").value("admin"));
        mvc.perform(get("/v1/abac/permissions").param("pageNo", "1").param("pageSize", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bindsPolicyPhaseAndPreservesLongIdsInTheEditorResponse() throws Exception {
        final var query = new AbacPolicyPageQuery("admin", "user:update", false, "#91", 1, 10, "id", "asc");
        final var rule = new AbacPolicyDto("2991021961741598720", "t001", "user:update", "true", false);
        final var row = new AbacWorkbenchPolicyVO(rule.id(), rule.tenant(), rule.permission(),
                rule.condition(), rule.preAuth(), 2);
        when(service.pagePolicies(query)).thenReturn(new PageImpl<>(List.of(row)));
        when(service.getPolicy("admin", "user:update", 2991021961741598720L)).thenReturn(rule);

        mvc.perform(get("/v1/abac/policies").param("serviceId", "admin").param("permission", "user:update")
                        .param("preAuth", "false").param("keyword", "#91").param("pageNo", "1").param("pageSize", "10")
                        .param("sort", "id").param("order", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageData[0].preAuth").value(false))
                .andExpect(jsonPath("$.data.pageData[0].executionOrder").value(2));
        mvc.perform(get("/v1/abac/policies").param("serviceId", "admin").param("permission", "user:update")
                        .param("id", "2991021961741598720"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("2991021961741598720"));
    }

    @Test
    void rejectsUnsupportedPolicySortFields() throws Exception {
        mvc.perform(get("/v1/abac/policies").param("serviceId", "admin").param("permission", "user:update")
                        .param("pageNo", "1").param("pageSize", "10").param("sort", "condition"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bindsReorderingOnTheExistingPolicyUpdateRoute() throws Exception {
        final var command = new AbacPolicyOrderCmd("admin", "user:update", true, 1);
        when(commands.move(2991021961741598720L, command)).thenReturn(Either.right(true));
        mvc.perform(put("/v1/abac/policies/2991021961741598720").param("action", "reorder")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId":"admin","permission":"user:update","preAuth":true,"position":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
    }
}
