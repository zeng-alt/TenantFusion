package com.github.zeng.alt.admin.query.api;

import java.util.List;

/**
 * 查询当前租户可选的流程参与者。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface WorkflowDirectoryQueryService {
    List<Entry> list(String kind);

    /**
     * @param label 显示名
     * @param value 引擎用户或候选组编码
     */
    public record Entry(String label, String value) { }
}
