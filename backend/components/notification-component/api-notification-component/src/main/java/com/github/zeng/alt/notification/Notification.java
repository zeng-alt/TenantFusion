package com.github.zeng.alt.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * 发送给指定租户和账号的业务消息。
 *
 * @param tenant 目标租户
 * @param recipient 收件账号
 * @param category 业务类别
 * @param subject 消息标题
 * @param content 纯文本正文
 * @param referenceId 来源业务标识
 * @param targetPath 站内跳转路径
 * @param dedupKey 可选去重键，在同一租户、账号和类别内生效
 * @param persistent 默认保存到收件箱，关闭时仅在线推送且不按存储去重
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Builder(toBuilder = true)
public record Notification(
    @NotBlank @Size(max = 64) String tenant,
    @NotBlank @Size(max = 255) String recipient,
    @NotBlank @Size(max = 32) String category,
    @NotBlank @Size(max = 255) String subject,
    @Size(max = 4000) String content,
    @Size(max = 255) String referenceId,
    @Size(max = 1024) @Pattern(regexp = "/(?!/).*") String targetPath,
    @Size(max = 255) String dedupKey,
    Boolean persistent
) {
    public Notification {
        persistent = !Boolean.FALSE.equals(persistent);
    }
}
