package com.github.zeng.alt.camunda.engine.api.deploy;

import java.util.Map;

/**
 * 已登记的流程服务 Bean 名称与对应 Java 类。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface DelegateCatalog {
    Map<String, String> entries();
}
