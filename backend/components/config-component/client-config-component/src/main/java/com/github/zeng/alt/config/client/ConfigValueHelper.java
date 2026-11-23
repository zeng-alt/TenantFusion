package com.github.zeng.alt.config.client;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.annotation.ConfigValue;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import org.springframework.util.PropertyPlaceholderHelper;

/**
 * ConfigValue 的分组内占位符解析与依赖键提取。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class ConfigValueHelper {
    private static final PropertyPlaceholderHelper PLACEHOLDERS =
            new PropertyPlaceholderHelper("${", "}", ":", '\\', false);
    private static final PropertyPlaceholderHelper DEPENDENCIES =
            new PropertyPlaceholderHelper("${", "}", ":", '\\', true);

    private ConfigValueHelper() {
    }

    static String resolve(ConfigValue binding, Function<String, Option<String>> values) {
        if (binding.value().contains("${")) {
            return Try.of(() -> PLACEHOLDERS.replacePlaceholders(binding.value(), key -> values.apply(key).getOrNull()))
                    .getOrElseThrow(error -> new ConfigException("配置占位符无法解析"));
        }
        return values.apply(binding.value())
                .orElse(() -> ConfigValue.NO_DEFAULT.equals(binding.defaultValue())
                        ? Option.none() : Option.some(binding.defaultValue()))
                .getOrElseThrow(() -> new ConfigException("配置不存在: " + binding.value()));
    }

    static Set<String> getKeys(String expression) {
        if (!expression.contains("${")) {
            return Set.of(expression);
        }
        final Set<String> keys = new HashSet<>();
        DEPENDENCIES.replacePlaceholders(expression, key -> {
            keys.add(key);
            return null;
        });
        return Set.copyOf(keys);
    }
}
