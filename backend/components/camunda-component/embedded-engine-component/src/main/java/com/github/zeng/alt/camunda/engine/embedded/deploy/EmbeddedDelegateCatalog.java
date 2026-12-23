package com.github.zeng.alt.camunda.engine.embedded.deploy;

import com.github.zeng.alt.camunda.engine.api.deploy.DelegateCatalog;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 按类型读取可用 Delegate，不触发懒加载业务 Bean。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
public class EmbeddedDelegateCatalog implements DelegateCatalog {
    private final ListableBeanFactory beans;

    public EmbeddedDelegateCatalog(ListableBeanFactory beans) {
        this.beans = beans;
    }

    @Override
    public Map<String, String> entries() {
        return Arrays.stream(beans.getBeanNamesForType(JavaDelegate.class, false, false))
                .collect(Collectors.toUnmodifiableMap(Function.identity(), name -> beans.getType(name).getName()));
    }
}
