package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.query.api.WorkflowDirectoryQueryService;
import com.github.zeng.alt.admin.query.api.WorkflowDirectoryQueryService.Entry;
import com.github.zeng.alt.api.rest.RestResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 仅返回当前租户可选的流程参与者。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/workflow-directory")
public class WorkflowDirectoryController {
    private final WorkflowDirectoryQueryService directory;

    @GetMapping
    public RestResponse<List<Entry>> list(@RequestParam(defaultValue = "users") String kind) {
        return RestResponse.success(directory.list(kind));
    }
}
