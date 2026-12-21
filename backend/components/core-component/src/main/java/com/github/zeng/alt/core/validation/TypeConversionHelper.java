package com.github.zeng.alt.core.validation;

import java.util.Arrays;
import java.util.Set;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2025年03月27日 17:26
 */
public class TypeConversionHelper {

    private static volatile JsonConversionContext jsonConversionContext;

    public TypeConversionHelper(JsonConversionContext context) {
        jsonConversionContext = context;
    }

    static boolean supports(String type) {
        final var context = jsonConversionContext;
        return context == null
                ? Arrays.stream(TargetType.values()).anyMatch(target -> target.getType().equals(type))
                : context.getTypes().contains(type);
    }

    public static <T> T convert(String type, String json) {
        return jsonConversionContext.convert(type, json);
    }


    public static Set<String> getTypes() {
        return jsonConversionContext.getTypes();
    }

    public static JsonConversionStrategy getStrategy(String type) {
        return jsonConversionContext.getStrategy(type);
    }
}
