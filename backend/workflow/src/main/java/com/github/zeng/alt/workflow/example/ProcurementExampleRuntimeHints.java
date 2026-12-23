package com.github.zeng.alt.workflow.example;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 在启用示例的原生镜像中包含表单和流程资源。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class ProcurementExampleRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.resources().registerPattern("workflow-examples/*");
    }
}
