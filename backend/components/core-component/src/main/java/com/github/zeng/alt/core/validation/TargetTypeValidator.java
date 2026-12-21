package com.github.zeng.alt.core.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.context.support.StaticMessageSource;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2025年03月28日 21:56
 */
public class TargetTypeValidator implements ConstraintValidator<TargetTypeValidation, String> {

    private String message;

    private final MessageSourceAccessor messageSource;

    public TargetTypeValidator() {
        this(new StaticMessageSource());
    }

    @Autowired
    public TargetTypeValidator(MessageSource source) {
        this.messageSource = new MessageSourceAccessor(source);
    }

    @Override
    public void initialize(TargetTypeValidation constraintAnnotation) {
        this.message = constraintAnnotation.message();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value != null && TypeConversionHelper.supports(value)) {
            return true;
        }
        final String translated = messageSource.getMessage(message, new Object[]{value}, message);
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(translated).addConstraintViolation();
        return false;
    }
}
