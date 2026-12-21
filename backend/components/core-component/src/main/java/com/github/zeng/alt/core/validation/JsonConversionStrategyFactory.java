package com.github.zeng.alt.core.validation;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2025年03月27日 16:59
 */
@Component
public class JsonConversionStrategyFactory {

    private final Map<String, JsonConversionStrategy> strategyByType;

    private static final JsonConversionStrategy NO_STRATEGY = new JsonConversionStrategy() {
        @Override
        public String getType() {
            return null;
        }

        @Override
        public <T> T convert(String json) {
            return (T) json;
        }
    };

    public JsonConversionStrategyFactory(ObjectProvider<JsonConversionStrategy> jsonConversionStrategies) {
        this.strategyByType = jsonConversionStrategies.orderedStream()
                .peek(strategy -> Assert.hasText(strategy.getType(), "转换策略必须声明类型"))
                .collect(Collectors.toUnmodifiableMap(JsonConversionStrategy::getType, strategy -> strategy,
                        (first, ignored) -> first));
    }

    public JsonConversionStrategy getStrategy(TargetType targetType) {
        return getStrategy(targetType.getType());
    }

    public JsonConversionStrategy getStrategy(String targetType) {
        return strategyByType.getOrDefault(targetType, NO_STRATEGY);
    }

    public Set<String> getTypes() {
        return strategyByType.keySet();
    }
}
