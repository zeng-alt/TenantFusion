package com.github.zeng.alt.event.jdbc;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * 单个服务固定事件存储的分页条件。
 *
 * @param kind 记录来源，空字符串表示全部
 * @param status 原始处理状态
 * @param keyword 事件类型、处理器、记录编号或业务键的字面搜索词
 * @param from 开始时间，包含边界
 * @param to 结束时间，不包含边界
 * @param pageNo 从一开始的页码
 * @param pageSize 每页记录数
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record EventPageQuery(
    @Pattern(regexp = "|MODULITH|OUTBOX") String kind,
    @Pattern(regexp = "|NEW|PUBLISHED|PROCESSING|RESUBMITTED|COMPLETED|FAILED|ABANDONED") String status,
    @Size(max = 200) String keyword,
    Instant from,
    Instant to,
    @Min(1) int pageNo,
    @Min(1) @Max(100) int pageSize
) {
    @AssertTrue(message = "结束时间必须晚于开始时间")
    public boolean isTimeRangeValid() {
        return from == null || to == null || from.isBefore(to);
    }
}
