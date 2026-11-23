package com.github.zeng.alt.config.client;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.annotation.ConfigBean;
import com.github.zeng.alt.config.annotation.ConfigValue;
import com.github.zeng.alt.config.event.ConfigChangeEvent;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.DestructionAwareBeanPostProcessor;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.ApplicationListener;
import org.springframework.core.PriorityOrdered;
import org.springframework.util.ReflectionUtils;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 普通 Bean 的配置字段注入与刷新；配置作用域继续负责需要重建的资源 Bean。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@RequiredArgsConstructor
public class ConfigValueBeanPostProcessor implements DestructionAwareBeanPostProcessor,
        ApplicationListener<ConfigChangeEvent>, PriorityOrdered {
    private final ConfigurableListableBeanFactory beans;
    private final Map<String, List<Runnable>> refreshByBean = new ConcurrentHashMap<>();

    @Override
    public int getOrder() {
        return HIGHEST_PRECEDENCE + 1;
    }

    @Override
    public Object postProcessBeforeInitialization(Object bean, String name) {
        final List<Runnable> refreshers = new ArrayList<>();
        ReflectionUtils.doWithFields(bean.getClass(), field -> {
            final ConfigValue binding = field.getAnnotation(ConfigValue.class);
            if (Modifier.isFinal(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) {
                throw new ConfigException("ConfigValue 只能标注非 final、非 static 实例字段: " + name + "." + field.getName());
            }
            final Runnable refresh = () -> bindCustom(bean, name, field, binding);
            refresh.run();
            refreshers.add(refresh);
        }, field -> field.isAnnotationPresent(ConfigValue.class));
        if (!refreshers.isEmpty() && beans.isSingleton(name)) {
            refreshByBean.put(name, List.copyOf(refreshers));
        }
        return bean;
    }

    @Override
    public void onApplicationEvent(ConfigChangeEvent event) {
        if (!beans.getBean(ConfigClientProperties.class).getAppCode().equals(event.getAppCode())) {
            return;
        }
        refreshByBean.forEach((name, refreshers) -> refreshers.forEach(refresh -> Try.run(refresh::run)
                .onFailure(error -> log.warn("Unable to refresh config fields for bean={} ({})",
                        name, error.getClass().getSimpleName()))));
    }

    @Override
    public void postProcessBeforeDestruction(Object bean, String name) {
        refreshByBean.remove(name);
    }

    private void bindCustom(Object bean, String name, Field field, ConfigValue binding) {
        final ConfigBean owner = beans.findAnnotationOnBean(name, ConfigBean.class, false);
        final String group = StringUtils.hasText(binding.group()) ? binding.group()
                : Option.of(owner).map(ConfigBean::group)
                        .getOrElse(() -> beans.getBean(ConfigClientProperties.class).getDefaultGroup());
        final var values = beans.getBean(ConfigTemplate.class).group(group).opsForValue();
        final String content = ConfigValueHelper.resolve(binding, values::getString);
        final Object value = convert(content, field);
        ReflectionUtils.makeAccessible(field);
        ReflectionUtils.setField(field, bean, value);
    }

    private Object convert(String content, Field field) {
        final var conversion = ApplicationConversionService.getSharedInstance();
        final Class<?> type = field.getType();
        return Try.of(() -> {
            if (type == boolean.class || type == Boolean.class) {
                if (!"true".equalsIgnoreCase(content.trim()) && !"false".equalsIgnoreCase(content.trim())) {
                    throw new IllegalArgumentException("Expected true or false");
                }
                return Boolean.valueOf(content.trim());
            }
            if (!type.isArray() && !Collection.class.isAssignableFrom(type) && !Map.class.isAssignableFrom(type)
                    && conversion.canConvert(String.class, type)) {
                return conversion.convert(content, type);
            }
            final ObjectMapper mapper = beans.getBeanProvider(ObjectMapper.class)
                    .getIfAvailable(() -> JsonMapper.builder().findAndAddModules().build());
            return mapper.readValue(content, mapper.constructType(field.getGenericType()));
        }).filter(value -> value != null)
                .getOrElseThrow(error -> new ConfigException("无法绑定配置字段: " + field.getDeclaringClass().getName()
                        + "." + field.getName()));
    }
}
