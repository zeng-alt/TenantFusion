package com.github.zeng.alt.config.server.service;



/**
 * 宿主贡献的配置审计身份来源。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface ConfigOperatorResolver {
    /** 返回可信的当前操作者，用于编辑历史与发布审计。 */
    String getOperator();
}
