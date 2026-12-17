package com.github.zeng.alt.oss.jdbc.controller;

import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.oss.jdbc.dao.OssFileDao;
import com.github.zeng.alt.oss.jdbc.dao.OssFileRecord;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * OSS 文件记录 CRUD 控制器（JDBC 版本）。
 * <p>
 * 与 JPA 版本的 {@code OssFileController} 提供相同 API 契约，
 * 但底层基于 {@link OssFileDao}（NamedParameterJdbcTemplate）。
 * 可通过 {@code oss.s3.crud.enabled=false} 禁用。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
@CommonsLog
@RestController
@RequestMapping("/oss-files")
@Tag(name = "OSS 文件记录管理（JDBC）")
@ConditionalOnClass(name = "org.springframework.web.bind.annotation.RestController")
@ConditionalOnProperty(prefix = "oss.s3.crud", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JdbcOssFileController {

    protected final OssFileDao ossFileDao;

    public JdbcOssFileController(OssFileDao ossFileDao) {
        this.ossFileDao = ossFileDao;
    }

    @GetMapping
    @Operation(summary = "分页查询文件记录")
    public PageRestResponse<OssFileRecord> list(
            @RequestParam(required = false) Integer pageNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(defaultValue = "file_id") String sort,
            @RequestParam(defaultValue = "desc") String order) {

        final var pagination = PageQuery.withFallback(pageNo, pageSize, page, pageSize);
        int offset = (int) pagination.offset();
        List<OssFileRecord> records = ossFileDao.findAll(offset, pageSize, sort, order);
        long total = ossFileDao.count();
        return PageRestResponse.of(records, total, pagination.getPageSize(), pagination.getPageNo());
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取文件记录详情")
    public RestResponse<OssFileRecord> detail(@PathVariable Long id, HttpServletResponse response) {
        return ossFileDao.findById(id).map(RestResponse::success).orElseGet(() -> notFound(response));
    }

    @PostMapping
    @Operation(summary = "创建文件记录")
    @Log(title = "新增文件记录", businessType = BusinessType.INSERT, excludeParamNames = {"url", "thumbnailUrl"})
    public RestResponse<OssFileRecord> create(@RequestBody OssFileRecord record) {
        long id = ossFileDao.insert(record);
        OssFileRecord saved = ossFileDao.findById(id).orElse(record);
        log.debug(LogMessage.format("OSS file record created (JDBC): id=%s, fileName=%s", id, saved.getFileName()));
        return RestResponse.success(saved);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新文件记录")
    @Log(title = "修改文件记录", businessType = BusinessType.UPDATE, excludeParamNames = {"url", "thumbnailUrl"})
    public RestResponse<OssFileRecord> update(
            @PathVariable Long id,
            @RequestBody OssFileRecord record,
            HttpServletResponse response
    ) {
        if (ossFileDao.findById(id).isEmpty()) {
            return notFound(response);
        }
        record.setFileId(id);
        ossFileDao.update(record);
        OssFileRecord saved = ossFileDao.findById(id).orElse(record);
        return RestResponse.success(saved);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除文件记录")
    @Log(title = "删除文件记录", businessType = BusinessType.DELETE)
    public RestResponse<Void> delete(@PathVariable Long id, HttpServletResponse response) {
        if (ossFileDao.findById(id).isEmpty()) {
            return notFound(response);
        }
        ossFileDao.deleteById(id);
        return RestResponse.success();
    }

    private <T> RestResponse<T> notFound(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        return RestResponse.<T>fail("文件记录不存在").code(HttpServletResponse.SC_NOT_FOUND);
    }
}
