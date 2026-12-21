package com.github.zeng.alt.core.validation;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

/**
 * 将长整型配置值按十进制解析。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
public class LongTypeJsonConversionStrategy extends JsonConversionStrategy {

    @Override
    public @NonNull <T> T convert(String jsonString) {
        return (T) Long.valueOf(jsonString);
    }

    @Override
    public @NonNull String getType() {
        return TargetType.LONG.getType();
    }
}
