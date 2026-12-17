package com.github.zeng.alt.workflow.controller;

import tools.jackson.databind.JsonNode;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.workflow.model.FormTemplateCreateCmd;
import com.github.zeng.alt.workflow.model.FormTemplatePublishedVO;
import com.github.zeng.alt.workflow.model.FormTemplateQuery;
import com.github.zeng.alt.workflow.model.FormTemplateSaveDraftCmd;
import com.github.zeng.alt.workflow.model.FormTemplateUpdateCmd;
import com.github.zeng.alt.workflow.model.FormTemplateVO;
import com.github.zeng.alt.workflow.model.FormTemplateVersionVO;
import com.github.zeng.alt.workflow.service.FormTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 动态表单模板管理控制器
 * <p>
 * 提供表单模板主数据 CRUD、草稿保存、版本发布、下线等接口，
 * 配合前端 FormKit 表单设计器（formkit-form-builder）使用。
 *
 * @author zengAlt
 */
@CommonsLog
@Tag(name = "动态表单管理")
@RestController
@RequestMapping("/v1/form")
@RequiredArgsConstructor
public class FormTemplateController {

    private final FormTemplateService formTemplateService;

    @Operation(summary = "分页查询表单模板")
    @GetMapping
    public PageRestResponse<FormTemplateVO> page(@ModelAttribute FormTemplateQuery query) {
        return formTemplateService.page(query);
    }

    @Operation(summary = "获取表单模板详情")
    @GetMapping("/{id}")
    public RestResponse<FormTemplateVO> detail(@PathVariable Long id) {
        return RestResponse.success(formTemplateService.getDetail(id));
    }

    @Operation(summary = "按模板编码获取运行态表单定义（当前已发布版本，供填表组件使用）")
    @GetMapping("/code/{code}")
    public RestResponse<FormTemplatePublishedVO> publishedByCode(@PathVariable String code) {
        return RestResponse.success(formTemplateService.getPublishedByCode(code));
    }

    @Operation(summary = "按模板编码获取表单数据结构（FormSchemaField[]，当前已发布版本）")
    @GetMapping("/code/{code}/schema")
    public RestResponse<JsonNode> schemaByCode(@PathVariable String code) {
        return RestResponse.success(formTemplateService.getSchemaByCode(code));
    }

    @Operation(summary = "按版本ID获取表单数据结构（FormSchemaField[]，任意版本）")
    @GetMapping("/versions/{versionId}/schema")
    public RestResponse<JsonNode> schemaByVersion(@PathVariable Long versionId) {
        return RestResponse.success(formTemplateService.getSchemaByVersion(versionId));
    }

    @Operation(summary = "创建表单模板")
    @PostMapping
    @Log(title = "新增表单模板", businessType = BusinessType.INSERT)
    public RestResponse<FormTemplateVO> create(@Valid @RequestBody FormTemplateCreateCmd cmd) {
        return RestResponse.success(formTemplateService.create(cmd));
    }

    @Operation(summary = "更新表单模板主数据")
    @PutMapping("/{id}")
    @Log(title = "修改表单模板", businessType = BusinessType.UPDATE)
    public RestResponse<FormTemplateVO> update(@PathVariable Long id, @Valid @RequestBody FormTemplateUpdateCmd cmd) {
        return RestResponse.success(formTemplateService.update(id, cmd));
    }

    @Operation(summary = "删除表单模板")
    @DeleteMapping("/{id}")
    @Log(title = "删除表单模板", businessType = BusinessType.DELETE)
    public RestResponse<Void> delete(@PathVariable Long id) {
        formTemplateService.delete(id);
        return RestResponse.success();
    }

    @Operation(summary = "查询表单模板版本列表")
    @GetMapping("/{id}/versions")
    public RestResponse<List<FormTemplateVersionVO>> versions(@PathVariable Long id) {
        return RestResponse.success(formTemplateService.versions(id));
    }

    @Operation(summary = "获取表单模板版本详情")
    @GetMapping("/versions/{templateId}/{version}")
    public RestResponse<FormTemplateVersionVO> versionDetail(@PathVariable Long templateId, @PathVariable Integer version) {
        return RestResponse.success(formTemplateService.getVersion(templateId, version));
    }

    @Operation(summary = "获取表单模板版本详情")
    @GetMapping("/versions/{versionId}")
    public RestResponse<FormTemplateVersionVO> versionDetail(@PathVariable Long versionId) {
        return RestResponse.success(formTemplateService.getVersion(versionId));
    }

    @Operation(summary = "保存表单模板草稿")
    @PostMapping("/{id}/draft")
    @Log(title = "保存表单模板草稿", businessType = BusinessType.UPDATE, excludeParamNames = "definition")
    public RestResponse<FormTemplateVersionVO> saveDraft(@PathVariable Long id, @Valid @RequestBody FormTemplateSaveDraftCmd cmd) {
        return RestResponse.success(formTemplateService.saveDraft(id, cmd));
    }

    @Operation(summary = "保存并发布表单模板草稿")
    @PostMapping("/{id}/publish-draft")
    @Log(title = "保存并发布表单模板", businessType = BusinessType.UPDATE, excludeParamNames = "definition")
    public RestResponse<FormTemplateVersionVO> publishDraft(@PathVariable Long id, @Valid @RequestBody FormTemplateSaveDraftCmd cmd) {
        return RestResponse.success(formTemplateService.saveAndPublish(id, cmd));
    }

    @Operation(summary = "上线表单模板版本（草稿或已下线 → 已发布，成为当前生效版本）")
    @PostMapping("/versions/{versionId}/publish")
    @Log(title = "发布表单模板版本", businessType = BusinessType.UPDATE, excludeParamNames = "definition")
    public RestResponse<FormTemplateVersionVO> publish(@PathVariable Long versionId) {
        return RestResponse.success(formTemplateService.publish(versionId));
    }

    @Operation(summary = "下线表单模板版本（已发布 → 已下线）")
    @PostMapping("/versions/{versionId}/offline")
    @Log(title = "下线表单模板版本", businessType = BusinessType.UPDATE, excludeParamNames = "definition")
    public RestResponse<FormTemplateVersionVO> offline(@PathVariable Long versionId) {
        return RestResponse.success(formTemplateService.offline(versionId));
    }
}
