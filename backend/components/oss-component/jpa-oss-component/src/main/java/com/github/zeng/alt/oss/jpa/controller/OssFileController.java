package com.github.zeng.alt.oss.jpa.controller;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.domain.base.BasePage;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.oss.jpa.entity.OssFileEntity;
import com.github.zeng.alt.oss.jpa.repository.OssFileRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.log.LogMessage;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * OSS 文件记录 CRUD 控制器。
 * <p>
 * 当引入 {@code jpa-oss-component} 后自动注册，提供文件记录的基本增删改查接口。
 * 可通过 {@code oss.s3.crud.enabled=false} 禁用。
 * <p>
 * 如需扩展或自定义行为，继承此类并覆盖对应方法即可。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
@CommonsLog
@RestController
@RequestMapping("/oss-files")
@Tag(name = "OSS 文件记录管理")
@ConditionalOnClass(name = "org.springframework.web.bind.annotation.RestController")
@ConditionalOnProperty(prefix = "oss.s3.crud", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OssFileController {

    protected final OssFileRepository repository;

    public OssFileController(OssFileRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Operation(summary = "分页查询文件记录")
    public PageRestResponse<OssFileEntity> list(OssFileQuery query) {
        return PageRestResponse.of(repository.findAll(query.toPage()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取文件记录详情")
    public RestResponse<OssFileEntity> detail(@PathVariable Long id, HttpServletResponse response) {
        return repository.findById(id).map(RestResponse::success).getOrElse(() -> notFound(response));
    }

    @PostMapping
    @Operation(summary = "创建文件记录")
    @Log(title = "新增文件记录", businessType = BusinessType.INSERT, excludeParamNames = {"url", "thumbnailUrl"})
    public RestResponse<OssFileEntity> create(@RequestBody OssFileEntity entity) {
        OssFileEntity saved = repository.save(entity);
        log.debug(LogMessage.format("OSS file record created: id={}, fileName={}", saved.getFileId(), saved.getFileName()));
        return RestResponse.success(saved);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新文件记录")
    @Log(title = "修改文件记录", businessType = BusinessType.UPDATE, excludeParamNames = {"url", "thumbnailUrl"})
    public RestResponse<OssFileEntity> update(
            @PathVariable Long id,
            @RequestBody OssFileEntity entity,
            HttpServletResponse response
    ) {
        if (repository.findById(id).isEmpty()) {
            return notFound(response);
        }
        entity.setFileId(id);
        OssFileEntity saved = repository.save(entity);
        return RestResponse.success(saved);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除文件记录")
    @Log(title = "删除文件记录", businessType = BusinessType.DELETE)
    public RestResponse<Void> delete(@PathVariable Long id, HttpServletResponse response) {
        if (repository.findById(id).isEmpty()) {
            return notFound(response);
        }
        repository.deleteById(id);
        return RestResponse.success();
    }

    private <T> RestResponse<T> notFound(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        return RestResponse.<T>fail("文件记录不存在").code(HttpServletResponse.SC_NOT_FOUND);
    }

    /**
     * OSS 文件分页查询参数。
     * <p>
     * 支持按文件名、原始文件名、存储类型过滤。
     * 可继承此类添加更多查询条件。
     */
    public static class OssFileQuery extends BasePage {

        private String fileName;
        private String originalFileName;
        private String storageType;
        private Integer status;

        public String getFileName() {
            return fileName;
        }

        public void setFileName(String fileName) {
            this.fileName = fileName;
        }

        public String getOriginalFileName() {
            return originalFileName;
        }

        public void setOriginalFileName(String originalFileName) {
            this.originalFileName = originalFileName;
        }

        public String getStorageType() {
            return storageType;
        }

        public void setStorageType(String storageType) {
            this.storageType = storageType;
        }

        public Integer getStatus() {
            return status;
        }

        public void setStatus(Integer status) {
            this.status = status;
        }
    }
}
