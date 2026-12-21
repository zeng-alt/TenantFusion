package com.github.zeng.alt.core.advice;

import com.github.zeng.alt.core.validation.BigDecimalTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.BooleanTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.DoubleTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.IntegerTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.JsonConversionContext;
import com.github.zeng.alt.core.validation.JsonConversionStrategyFactory;
import com.github.zeng.alt.core.validation.ListTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.LocalDateTimeTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.LocalDateTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.LocalTimeTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.LongTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.StringTypeJsonConversionStrategy;
import com.github.zeng.alt.core.validation.TypeConversionHelper;
import com.github.zeng.alt.json.JsonConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.context.support.MessageSourceAccessor;

/**
 * @author zengJiaJun
 * @since 2026年06月30日
 * @version 1.0
 */
@AutoConfiguration
@Import({
        JsonConfiguration.class,
        JsonConversionContext.class,
        JsonConversionStrategyFactory.class,
        TypeConversionHelper.class,
        BigDecimalTypeJsonConversionStrategy.class,
        BooleanTypeJsonConversionStrategy.class,
        DoubleTypeJsonConversionStrategy.class,
        IntegerTypeJsonConversionStrategy.class,
        ListTypeJsonConversionStrategy.class,
        LocalDateTimeTypeJsonConversionStrategy.class,
        LocalDateTypeJsonConversionStrategy.class,
        LocalTimeTypeJsonConversionStrategy.class,
        LongTypeJsonConversionStrategy.class,
        StringTypeJsonConversionStrategy.class
})
@ImportRuntimeHints(LoggingRuntimeHints.class)
public class CoreConfig {

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public CustomErrorAttributes customErrorAttributes() {
        return new CustomErrorAttributes();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public GlobalServletExceptionAdvice globalServletExceptionAdvice() {
        return new GlobalServletExceptionAdvice();
    }

    @Bean
    public GlobalExceptionAdvice globalExceptionAdvice(ObjectProvider<MessageSourceAccessor> provider) {
        return new GlobalExceptionAdvice(provider);
    }
}
