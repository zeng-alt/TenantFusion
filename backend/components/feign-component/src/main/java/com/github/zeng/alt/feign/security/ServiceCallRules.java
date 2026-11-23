package com.github.zeng.alt.feign.security;

import java.util.ArrayList;
import java.util.List;

/**
 * 内部接口规则的类型化装配入口，先贡献者规则后组件默认规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class ServiceCallRules {
    private final List<ServiceCallRule> rules = new ArrayList<>();

    public ServiceCallRules add(ServiceCallRule rule) {
        rules.add(rule);
        return this;
    }

    public List<ServiceCallRule> build() {
        return List.copyOf(rules);
    }
}
