package com.github.zeng.alt.workflow.controller;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.workflow.model.AssignmentVO;
import com.github.zeng.alt.workflow.model.StartDraftVO;
import com.github.zeng.alt.workflow.model.AssignmentCmd;
import com.github.zeng.alt.workflow.mapper.WorkbenchMapper;
import com.github.zeng.alt.workflow.model.StartDraftCmd;
import com.github.zeng.alt.workflow.service.impl.AssignmentService;
import com.github.zeng.alt.workflow.service.impl.DesignerCatalogService;
import com.github.zeng.alt.workflow.service.impl.StartDraftService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 设计资源、个人草稿、代理。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/workflow")
@RequiredArgsConstructor
public class WorkflowWorkspaceController {
    private final DesignerCatalogService catalog;
    private final AssignmentService assignments;
    private final StartDraftService drafts;
    private final WorkbenchMapper mapper;

    @GetMapping("/designer/catalog")
    public RestResponse<Map<String, List<DesignerCatalogService.Entry>>> catalog() {
        return RestResponse.success(catalog.list());
    }

    @GetMapping("/assignments")
    public RestResponse<List<AssignmentVO>> assignments(@RequestParam String kind) {
        return RestResponse.success(assignments.list(kind).stream().map(mapper::toVO).toList());
    }

    @PostMapping("/assignments")
    public RestResponse<Void> save(@RequestBody @Valid AssignmentCmd cmd) {
        assignments.save(cmd);
        return RestResponse.success();
    }

    @GetMapping("/drafts")
    public RestResponse<List<StartDraftVO>> drafts() {
        return RestResponse.success(drafts.list().stream().map(mapper::toVO).toList());
    }

    @PostMapping("/drafts")
    public RestResponse<Long> saveDraft(@RequestBody @Valid StartDraftCmd cmd) {
        return RestResponse.success(drafts.save(cmd));
    }

    @DeleteMapping("/drafts/{id}")
    public RestResponse<Void> deleteDraft(@PathVariable Long id) {
        drafts.delete(id);
        return RestResponse.success();
    }
}
