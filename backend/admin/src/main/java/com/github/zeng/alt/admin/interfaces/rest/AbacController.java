package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCmd;
import com.github.zeng.alt.admin.domain.command.AbacPolicyCommandService;
import com.github.zeng.alt.admin.domain.command.AbacPolicyOrderCmd;
import com.github.zeng.alt.admin.domain.command.AbacRoleGrantCommandService;
import com.github.zeng.alt.admin.domain.command.RoleOperationCmd;
import com.github.zeng.alt.admin.domain.model.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.api.dto.AbacPermissionCatalogQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationVO;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.api.rest.PageEntity;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.abac.method.AbacSchemaDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

/**
 * ABAC 编辑、字段元数据及后端模拟求值端点。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/abac")
@RequiredArgsConstructor
@RegisterReflectionForBinding({AbacPolicyCmd.class, AbacPolicyOrderCmd.class, RoleOperationCmd.class,
        AbacPermissionCatalogQuery.class, AbacPermissionCatalogVO.class, AbacWorkbenchPolicyVO.class,
        AbacPolicyPageQuery.class, PageEntity.class, PageRestResponse.class})
public class AbacController {
    private final AbacWorkbenchQueryService queries;
    private final AbacPolicyCommandService policyCommands;
    private final AbacRoleGrantCommandService roleCommands;

    @GetMapping(value = "/permissions", params = {"!pageNo", "!view"})
    public RestResponse<List<SecurityOperationVO>> permissions() {
        return RestResponse.success(queries.listPermissions());
    }

    @GetMapping(value = "/permissions", params = "pageNo")
    public PageRestResponse<AbacPermissionCatalogVO> pagePermissions(@Valid @ModelAttribute AbacPermissionCatalogQuery query) {
        return pageResponse(queries.pagePermissions(query));
    }

    @GetMapping(value = "/permissions", params = {"view=services", "!pageNo"})
    public RestResponse<List<String>> permissionServices() {
        return RestResponse.success(queries.listPermissionServices());
    }

    @GetMapping("/role-grants")
    public RestResponse<Set<String>> listRoleGrants(@RequestParam String permission) {
        return RestResponse.success(queries.listRoleGrants(permission));
    }

    @PutMapping("/role-grants")
    public RestResponse<Set<String>> updateRoleGrants(
            @RequestParam String permission, @Valid @RequestBody RoleOperationCmd command
    ) {
        return roleCommands.update(permission, command.roleCodes()).fold(RestResponse::fail, RestResponse::success);
    }

    @GetMapping("/metadata")
    public RestResponse<AbacSchemaDto> metadata(
            @RequestParam String permission, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(queries.schema(permission, serviceId));
    }

    @GetMapping(value = "/policies", params = {"!pageNo", "!id"})
    public RestResponse<List<AbacPolicyDto>> policies(@RequestParam String permission) {
        return RestResponse.success(queries.listPolicies(permission));
    }

    @GetMapping(value = "/policies", params = {"pageNo", "!id"})
    public PageRestResponse<AbacWorkbenchPolicyVO> pagePolicies(@Valid @ModelAttribute AbacPolicyPageQuery query) {
        return pageResponse(queries.pagePolicies(query));
    }

    @GetMapping(value = "/policies", params = {"id", "!pageNo"})
    public RestResponse<AbacPolicyDto> detail(
            @RequestParam String serviceId, @RequestParam String permission, @RequestParam Long id
    ) {
        return RestResponse.success(queries.getPolicy(serviceId, permission, id));
    }

    @PostMapping("/simulations")
    public RestResponse<AbacSimulationVO> simulate(
            @Valid @RequestBody AbacSimulationCmd command, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(queries.simulate(command, serviceId));
    }

    @PostMapping("/policies")
    public RestResponse<AbacPolicyDto> create(
            @Valid @RequestBody AbacPolicyCmd command, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(policyCommands.create(command, serviceId)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PutMapping("/policies/{id}")
    public RestResponse<AbacPolicyDto> update(
            @PathVariable String id, @Valid @RequestBody AbacPolicyCmd command, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(policyCommands.update(id, command, serviceId)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PutMapping(value = "/policies/{id}", params = "action=reorder")
    public RestResponse<Boolean> move(@PathVariable Long id, @Valid @RequestBody AbacPolicyOrderCmd command) {
        return RestResponse.success(policyCommands.move(id, command)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @DeleteMapping("/policies/{id}")
    public RestResponse<Boolean> delete(@PathVariable String id) {
        return RestResponse.success(policyCommands.delete(id)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PostMapping("/policies/refresh")
    public RestResponse<Boolean> refresh(@RequestParam String permission) {
        return RestResponse.success(policyCommands.refresh(permission)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    private <T> PageRestResponse<T> pageResponse(Page<T> page) {
        return PageRestResponse.of(page.getContent(), page.getTotalElements(), page.getSize(), page.getNumber() + 1);
    }
}
