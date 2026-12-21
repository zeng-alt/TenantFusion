package com.github.zeng.alt.core.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2025年03月28日 10:55
 */
@Target({ ElementType.FIELD, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TargetTypeValidator.class)
public @interface TargetTypeValidation {
    String message() default "类型不匹配";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
