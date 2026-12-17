package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCmd;
import com.github.zeng.alt.admin.domain.command.handler.AbacPolicyCommandHandler;
import com.github.zeng.alt.admin.domain.command.AbacPolicyOrderCmd;
import com.github.zeng.alt.admin.domain.command.handler.AbacRoleGrantCommandHandler;
import com.github.zeng.alt.admin.domain.command.RoleOperationCmd;
import com.github.zeng.alt.admin.domain.port.query.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.api.dto.AbacPermissionCatalogQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationVO;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.security.abac.method.AbacSchemaDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
public class AbacController {
    private final AbacWorkbenchQueryService queries;
    private final AbacPolicyCommandHandler policyCommands;
    private final AbacRoleGrantCommandHandler roleCommands;

    @GetMapping("/permissions")
    public RestResponse<List<SecurityOperationVO>> permissions() {
        return RestResponse.success(queries.listPermissions());
    }

    @GetMapping("/permissions/page")
    public PageRestResponse<AbacPermissionCatalogVO> pagePermissions(@Valid @ModelAttribute AbacPermissionCatalogQuery query) {
        return PageRestResponse.of(queries.pagePermissions(query));
    }

    @GetMapping("/permissions/services")
    public RestResponse<List<String>> permissionServices() {
        return RestResponse.success(queries.listPermissionServices());
    }

    @GetMapping("/role-grants")
    public RestResponse<Set<String>> listRoleGrants(@RequestParam String permission) {
        return RestResponse.success(queries.listRoleGrants(permission));
    }

    @PutMapping("/role-grants")
    @Log(title = "更新 ABAC 角色授权", businessType = BusinessType.GRANT)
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

    @GetMapping("/policies")
    public RestResponse<List<AbacPolicyDto>> policies(@RequestParam String permission) {
        return RestResponse.success(queries.listPolicies(permission));
    }

    @GetMapping("/policies/page")
    public PageRestResponse<AbacWorkbenchPolicyVO> pagePolicies(@Valid @ModelAttribute AbacPolicyPageQuery query) {
        return PageRestResponse.of(queries.pagePolicies(query));
    }

    @GetMapping("/policies/{id}")
    public RestResponse<AbacPolicyDto> detail(
            @PathVariable Long id, @RequestParam String serviceId, @RequestParam String permission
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
    @Log(title = "新增 ABAC 策略", businessType = BusinessType.INSERT)
    public RestResponse<AbacPolicyDto> create(
            @Valid @RequestBody AbacPolicyCmd command, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(policyCommands.create(command, serviceId)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PutMapping("/policies/{id}")
    @Log(title = "修改 ABAC 策略", businessType = BusinessType.UPDATE)
    public RestResponse<AbacPolicyDto> update(
            @PathVariable String id, @Valid @RequestBody AbacPolicyCmd command, @RequestParam(required = false) String serviceId
    ) {
        return RestResponse.success(policyCommands.update(id, command, serviceId)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PutMapping("/policies/{id}/order")
    @Log(title = "调整 ABAC 策略顺序", businessType = BusinessType.UPDATE)
    public RestResponse<Boolean> move(@PathVariable Long id, @Valid @RequestBody AbacPolicyOrderCmd command) {
        return RestResponse.success(policyCommands.move(id, command)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @DeleteMapping("/policies/{id}")
    @Log(title = "删除 ABAC 策略", businessType = BusinessType.DELETE)
    public RestResponse<Boolean> delete(@PathVariable String id) {
        return RestResponse.success(policyCommands.delete(id)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }

    @PostMapping("/policies/refresh")
    @Log(title = "刷新 ABAC 策略缓存", businessType = BusinessType.OTHER)
    public RestResponse<Boolean> refresh(@RequestParam String permission) {
        return RestResponse.success(policyCommands.refresh(permission)
                .getOrElseThrow(failure -> new BaseException(400, failure.message())));
    }
}
