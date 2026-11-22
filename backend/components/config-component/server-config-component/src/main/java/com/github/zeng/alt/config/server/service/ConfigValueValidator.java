package com.github.zeng.alt.config.server.service;

import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

/**
 * 参数值的边界类型校验。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigValueValidator {
    private static final Set<String> TYPES = Set.of("STRING", "INTEGER", "DECIMAL", "BOOLEAN", "JSON");
    private final ObjectMapper mapper;

    public String getType(String valueType, String format) {
        return Option.of(valueType).getOrElse("json".equals(format) ? "JSON" : "STRING");
    }

    public Either<String, String> validate(String content, String valueType) {
        if (!TYPES.contains(valueType)) {
            return Either.left("不支持的参数类型: " + valueType);
        }
        final boolean valid = switch (valueType) {
            case "INTEGER" -> Try.of(() -> new BigInteger(content.trim())).isSuccess();
            case "DECIMAL" -> Try.of(() -> new BigDecimal(content.trim())).isSuccess();
            case "BOOLEAN" -> Set.of("true", "false").contains(content.trim().toLowerCase(java.util.Locale.ROOT));
            case "JSON" -> Try.of(() -> mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(content)).filter(node -> !node.isMissingNode()).isSuccess();
            default -> true;
        };
        return valid ? Either.right(content) : Either.left("参数内容不符合 " + valueType + " 类型");
    }
}
