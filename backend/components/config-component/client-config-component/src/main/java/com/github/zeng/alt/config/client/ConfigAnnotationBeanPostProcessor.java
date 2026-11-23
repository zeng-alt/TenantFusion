package com.github.zeng.alt.config.client;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.ConfigSubscriptionHandler;
import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.annotation.ConfigListener;
import com.github.zeng.alt.config.event.ConfigChangeEvent;
import com.github.zeng.alt.config.event.ConfigChangeListener;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.aop.scope.ScopedProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ReflectionUtils;

/**
 * 配置方法监听器注册；监听器始终通过 Spring Bean 代理调用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigAnnotationBeanPostProcessor implements
        BeanPostProcessor,
        SmartInitializingSingleton,
        DisposableBean {
    private final ConfigurableListableBeanFactory beans;
    private final List<ConfigSubscriptionHandler> subscriptions = new ArrayList<>();

    @Override
    public void afterSingletonsInstantiated() {
        Arrays.stream(beans.getBeanDefinitionNames()).filter(name -> !ScopedProxyUtils.isScopedTarget(name))
                .forEach(this::registerListeners);
    }

    private void registerListeners(String name) {
        final String target = ScopedProxyUtils.getTargetBeanName(name);
        final Class<?> type = beans.getType(beans.containsBeanDefinition(target) ? target : name, false);
        if (type == null || type.getName().startsWith("org.springframework.")) {
            return;
        }
        MethodIntrospector.selectMethods(
            type,
            (MethodIntrospector.MetadataLookup<ConfigListener>) method ->
                    AnnotatedElementUtils.findMergedAnnotation(method, ConfigListener.class)
        )
                .forEach((method, binding) -> registerListener(name, method, binding));
    }

    private void registerListener(String name, Method method, ConfigListener binding) {
        if (!Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())
                || method.getParameterCount() > 1
                || (method.getParameterCount() == 1 && method.getParameterTypes()[0] != ConfigChangeEvent.class)
                || binding.keys().length == 0) {
            throw new ConfigException("ConfigListener 需要 keys 和 public 方法，接受零个参数或一个 ConfigChangeEvent: " + method);
        }
        final ConfigChangeListener listener = event -> invoke(name, method, event);
        final ConfigTemplate template = beans.getBean(ConfigTemplate.class).group(binding.group());
        Arrays.stream(binding.keys()).forEach(key -> subscriptions.add(template.subscribe(key, listener)));
    }

    private void invoke(String name, Method method, ConfigChangeEvent event) {
        final Object bean = beans.getBean(name);
        final Method invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        ReflectionUtils.makeAccessible(invocable);
        ReflectionUtils.invokeMethod(
            invocable,
            bean,
            method.getParameterCount() == 0 ? new Object[0] : new Object[]{event}
        );
    }

    @Override
    public void destroy() {
        subscriptions.forEach(ConfigSubscriptionHandler::close);
    }
}
