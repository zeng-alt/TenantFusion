package com.github.zeng.alt.workflow.controller;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.workflow.model.ApprovalLogVO;
import com.github.zeng.alt.workflow.model.ApprovalCmd;
import com.github.zeng.alt.workflow.model.WorkbenchQuery;
import com.github.zeng.alt.workflow.service.impl.ApprovalService;
import com.github.zeng.alt.workflow.service.impl.WorkbenchQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工作台按当前用户查询并办理流程。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/workflow")
@RequiredArgsConstructor
public class ApprovalController {
    private final ApprovalService approvals;
    private final WorkbenchQueryService workbench;

    @GetMapping("/tasks/{id}/options")
    public RestResponse<ApprovalService.Options> options(@PathVariable String id) {
        return RestResponse.success(approvals.options(id));
    }

    @PostMapping("/tasks/{id}/actions")
    public RestResponse<Void> execute(@PathVariable String id, @Valid @RequestBody ApprovalCmd cmd) {
        approvals.execute(id, cmd);
        return RestResponse.success();
    }

    @GetMapping("/mine/done")
    public PageRestResponse<ApprovalLogVO> done(@Valid @ModelAttribute WorkbenchQuery query) {
        return workbench.done(query);
    }

    @GetMapping("/mine/copied")
    public PageRestResponse<ApprovalLogVO> copied(@Valid @ModelAttribute WorkbenchQuery query) {
        return workbench.copied(query);
    }

    @GetMapping("/instances/{id}/timeline")
    public RestResponse<List<ApprovalLogVO>> timeline(@PathVariable String id) {
        return RestResponse.success(workbench.timeline(id));
    }

    @PostMapping("/instances/{id}/remind")
    public RestResponse<Void> remind(@PathVariable String id) {
        approvals.remind(id);
        return RestResponse.success();
    }

    @PostMapping("/instances/{id}/withdraw")
    public RestResponse<Void> withdraw(@PathVariable String id, @RequestParam(defaultValue = "发起人撤回") String reason) {
        approvals.withdraw(id, reason);
        return RestResponse.success();
    }
}
