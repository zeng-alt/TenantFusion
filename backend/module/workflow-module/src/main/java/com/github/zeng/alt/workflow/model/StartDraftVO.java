package com.github.zeng.alt.workflow.model;

import java.time.LocalDateTime;

/**
 * 申请草稿快照。
 *
 * @param id 草稿标识
 * @param title 申请标题
 * @param payload 表单数据
 * @param savedAt 保存时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record StartDraftVO(
    String id,
    String title,
    String payload,
    LocalDateTime savedAt
) {
}
