package com.github.zeng.alt.security.abac;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 方法上下文契约：实参数组与参数映射防御性拷贝，权限码透传。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacMethodContextTest {

    @Test
    void shouldDefensivelyCopyArgsAndParamMap() throws Exception {
        final Object[] args = {42L};
        final Map<String, Object> params = new HashMap<>(Map.of("p0", 42L));
        final AbacMethodContext context = new AbacMethodContext(
                Object.class.getMethod("toString"), AbacMethodContextTest.class, args, params, "user:update");

        args[0] = 99L;
        params.put("p0", 99L);

        assertThat(context.args()[0]).isEqualTo(42L);
        assertThat(context.paramByName().get("p0")).isEqualTo(42L);
        assertThat(context.permission()).isEqualTo("user:update");
        assertThatThrownBy(() -> context.paramByName().put("x", 1L))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void convertsPresentParametersAndUsesDefaultsOnlyForMissingValues() throws Exception {
        final Map<String, Object> parameters = new HashMap<>(Map.of("p0", "42"));
        parameters.put("p1", null);
        final var context = new AbacMethodContext(Object.class.getMethod("toString"),
                AbacMethodContextTest.class, new Object[]{"42", null}, parameters, "user:update");

        assertThat(context.getParameter("p0", Long.class)).isEqualTo(42L);
        assertThat(context.getParameter("p0", Long.class, 9L)).isEqualTo(42L);
        assertThat(context.getParameter("p1", Long.class, 9L)).isEqualTo(9L);
        assertThat(context.getParameter("p2", Long.class, 9L)).isEqualTo(9L);
        assertThatThrownBy(() -> context.getParameter("p1", Long.class))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("p1");
        assertThatThrownBy(() -> context.getParameter("p2", Long.class))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("p2");
    }

    @Test
    void reportsConversionFailuresEvenWhenADefaultIsProvided() throws Exception {
        final var context = new AbacMethodContext(Object.class.getMethod("toString"),
                AbacMethodContextTest.class, new Object[]{"abc", ""}, Map.of("p0", "abc", "p1", ""), "user:update");

        assertThatThrownBy(() -> context.getParameter("p0", Long.class))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("p0", "java.lang.Long");
        assertThatThrownBy(() -> context.getParameter("p0", Long.class, 9L))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("p0", "java.lang.Long");
        assertThatThrownBy(() -> context.getParameter("p1", Long.class, 9L))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("p1", "java.lang.Long");
    }
}
