package com.github.zeng.alt.feign.security;



/**
 * 向公共服务认证组件贡献最窄的接口及资源规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface ServiceCallRulesCustomizer {
    void customize(ServiceCallRules rules);
}
