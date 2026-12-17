package com.github.zeng.alt.camunda.engine.embedded;

import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.exception.NullValueException;
import org.operaton.bpm.engine.impl.ProcessEngineLogger;
import org.operaton.bpm.engine.impl.el.CommandContextFunctions;
import org.operaton.bpm.engine.impl.el.DateTimeFunctions;
import org.operaton.bpm.engine.impl.persistence.entity.TaskEntity;
import org.operaton.bpm.engine.impl.util.ImmutablePair;
import org.operaton.spin.Spin;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.TypeReference;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import java.security.SecureRandom;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 覆盖引擎启动、加载映射和解析 BPMN 时使用的动态入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class OperatonRuntimeHintsTest {

    @Test
    void retainsTheJerseySpringBridgeAndSpinScript() {
        final var hints = new RuntimeHints();
        new OperatonRuntimeHints().registerHints(hints, getClass().getClassLoader());
        for (String name : List.of("org.jvnet.hk2.spring.bridge.internal.SpringScopeContext",
                "org.glassfish.jersey.internal.JaxrsProviders")) {
            assertThat(hints.reflection().getTypeHint(TypeReference.of(name)).getMemberCategories())
                    .contains(MemberCategory.INVOKE_DECLARED_CONSTRUCTORS);
        }
        assertThat(RuntimeHintsPredicates.resource().forResource("script/env/javascript/spin.js").test(hints)).isTrue();
    }

    @Test
    void csrfFilterCanInstantiateItsDefaultRandomGenerator() throws Exception {
        final var hints = new RuntimeHints();
        new OperatonRuntimeHints().registerHints(hints, getClass().getClassLoader());
        assertThat(RuntimeHintsPredicates.reflection().onConstructorInvocation(SecureRandom.class.getConstructor())
                .test(hints)).isTrue();
    }

    @Test
    void resolvesJuelFunctionsBeforeStartingTheEngine() throws Exception {
        final var hints = new RuntimeHints();
        new OperatonRuntimeHints().registerHints(hints, getClass().getClassLoader());
        final var reflection = RuntimeHintsPredicates.reflection();
        assertThat(reflection.onMethodInvocation(CommandContextFunctions.class, "currentUser").test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(DateTimeFunctions.class, "now").test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(Spin.class.getMethod("JSON", Object.class)).test(hints)).isTrue();
        assertThat(reflection.onConstructorInvocation(NullValueException.class.getConstructor(String.class))
                .test(hints)).isTrue();
    }

    @Test
    void retainsLoggerConstructorsAndMybatisMappings() throws Exception {
        final var hints = new RuntimeHints();
        new OperatonRuntimeHints().registerHints(hints, getClass().getClassLoader());
        final var reflection = RuntimeHintsPredicates.reflection();
        assertThat(reflection.onConstructorInvocation(ProcessEngineLogger.class.getConstructor()).test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(TaskEntity.class, "getName").test(hints)).isTrue();
        assertThat(hints.reflection().getTypeHint(ImmutablePair.class)).isNotNull();
    }

    @Test
    void retainsSchemaResourcesAndEngineScripts() {
        final var hints = new RuntimeHints();
        new OperatonRuntimeHints().registerHints(hints, getClass().getClassLoader());
        final var resource = RuntimeHintsPredicates.resource();
        assertThat(resource.forResource("org/operaton/bpm/engine/impl/mapping/mappings.xml").test(hints)).isTrue();
        assertThat(resource.forResource("org/operaton/bpm/engine/impl/mapping/entity/Task.xml").test(hints)).isTrue();
        assertThat(resource.forResource("org/operaton/bpm/engine/db/create/activiti.h2.create.engine.sql")
                .test(hints)).isTrue();
        assertThat(resource.forResource("org/operaton/bpm/model/bpmn/schema/BPMN20.xsd").test(hints)).isTrue();
    }
}
