package com.github.zeng.alt.core.validation;

import com.github.zeng.alt.core.advice.CoreConfig;
import jakarta.validation.Validation;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TypeConversionHelper 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TypeConversionHelperTest {
    @Test
    void validatesAndConvertsRegisteredTypes() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(CoreConfig.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(TypeConversionHelper.class);
                    try (var factory = Validation.buildDefaultValidatorFactory()) {
                        final var validator = factory.getValidator();
                        final var number = new Example("Long", "42");
                        assertThat(validator.validate(number)).isEmpty();
                        assertThat(number.<Long>getTargetValue()).isEqualTo(42L);
                        assertThat(validator.validate(new Example("unknown", "42"))).hasSize(1);
                    }
                });
    }

    @Getter
    @RequiredArgsConstructor
    private static final class Example implements TypeEntity {
        private final String type;
        private final String value;
    }
}
