package com.github.zeng.alt.camunda.engine.api.decision;

import java.util.List;

/**
 * 当前租户部署的决策定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DecisionCatalog {
    /**
     * @param key 决策编码
     * @param name 决策名称
     * @param version 引擎版本号
     */
    record Decision(String key, String name, Integer version) { }

    List<Decision> list(String tenant);
}
