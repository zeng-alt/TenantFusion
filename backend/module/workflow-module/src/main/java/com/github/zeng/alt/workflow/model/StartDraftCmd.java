package com.github.zeng.alt.workflow.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 申请草稿。
 *
 * @param id 草稿标识，首次保存可省略
 * @param title 标题
 * @param payload 表单草稿 JSON
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record StartDraftCmd(
    Long id,
    @NotBlank @Size(max = 255) String title,
    @NotBlank @Size(max = 500000) String payload
) {
}
