package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.entity.HttpResource;
import com.github.zeng.alt.admin.infrastructure.repository.HttpResourceRepository;
import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.domain.base.BasePage;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "资源管理")
@RestController
@RequestMapping("/v1/resource")
@RequiredArgsConstructor
public class ResourceController {

    private final HttpResourceRepository httpResourceRepository;

    @Operation(summary = "分页查询HTTP资源（支持按menuId筛选）")
    @GetMapping("/http/page")
    public PageRestResponse<HttpResource> pageHttp(
            @RequestParam(required = false) Integer pageNo,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long menuId) {
        final var pagination = PageQuery.withFallback(pageNo, pageSize, page, size);
        final var pageable = BasePage.toPage(pagination.getPageNo(), pagination.getPageSize());
        var pageResult = menuId != null
            ? httpResourceRepository.findByMenuId(menuId, pageable)
            : httpResourceRepository.findAll(pageable);
        return PageRestResponse.of(pageResult);
    }

    @Operation(summary = "批量关联HTTP资源到菜单")
    @PostMapping("/http/associate")
    @Transactional
    @Log(title = "关联菜单与 HTTP 资源", businessType = BusinessType.UPDATE)
    public RestResponse<Void> associateHttp(@RequestBody List<Map<String, Long>> resources) {
        for (var item : resources) {
            var opt = httpResourceRepository.findById(item.get("id"));
            if (opt.isDefined()) {
                var resource = opt.get();
                resource.setMenuId(item.get("menuId"));
                httpResourceRepository.save(resource);
            }
        }
        return RestResponse.success();
    }

    @Operation(summary = "取消HTTP资源的菜单关联")
    @PatchMapping("/http/{id}/disconnect")
    @Transactional
    @Log(title = "解除菜单与 HTTP 资源关联", businessType = BusinessType.UPDATE)
    public RestResponse<Void> disconnectHttp(@PathVariable Long id) {
        var opt = httpResourceRepository.findById(id);
        if (opt.isDefined()) {
            var resource = opt.get();
            resource.setMenuId(null);
            httpResourceRepository.save(resource);
        }
        return RestResponse.success();
    }
}
