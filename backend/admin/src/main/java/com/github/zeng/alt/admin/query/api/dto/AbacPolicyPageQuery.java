package com.github.zeng.alt.admin.query.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 按选定方法权限检索授权策略。
 *
 * @param serviceId 选定权限所属服务
 * @param permission 方法权限编码
 * @param preAuth 授权阶段，空值表示全部阶段
 * @param keyword 策略 ID 或表达式片段
 * @param pageNo 从 1 开始的页码
 * @param pageSize 每页条数
 * @param sort 列表排序列，支持策略 ID、授权阶段和执行顺序
 * @param order 排序方向，空值时降序
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPolicyPageQuery(
        @NotBlank @Size(max = 100) String serviceId,
        @NotBlank @Size(max = 128) String permission,
        Boolean preAuth,
        @Size(max = 256) String keyword,
        @Min(1) int pageNo,
        @Min(1) @Max(100) int pageSize,
        @Pattern(regexp = "id|preAuth|executionOrder") String sort,
        @Pattern(regexp = "asc|desc") String order
) {
}
