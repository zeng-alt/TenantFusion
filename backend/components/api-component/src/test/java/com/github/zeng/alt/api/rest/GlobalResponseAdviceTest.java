package com.github.zeng.alt.api.rest;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.context.support.StaticMessageSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GlobalResponseAdvice 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class GlobalResponseAdviceTest {
    @Test
    void extractsEntireTextAfterEitherPrefix() {
        final var advice = new GlobalResponseAdvice(new MessageSourceAccessor(new StaticMessageSource()));
        final var ok = (RestResponse<?>) advice.beforeBodyWrite("ok:保存成功", null, null, null, null, null);
        final var failure = (ErrorResponseEntity) advice.beforeBodyWrite("fail:保存失败", null, null, null, null, null);
        assertThat(ok.getTitle()).isEqualTo("保存成功");
        assertThat(failure.getBody().getDetail()).isEqualTo("保存失败");
    }
}
