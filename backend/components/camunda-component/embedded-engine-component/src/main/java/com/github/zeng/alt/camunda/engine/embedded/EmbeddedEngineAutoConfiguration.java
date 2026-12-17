package com.github.zeng.alt.camunda.engine.embedded;

import org.operaton.bpm.spring.boot.starter.OperatonBpmAutoConfiguration;
import org.operaton.bpm.spring.boot.starter.configuration.OperatonMetricsConfiguration;
import org.operaton.bpm.spring.boot.starter.configuration.impl.DefaultMetricsConfiguration;
import org.operaton.bpm.spring.boot.starter.property.OperatonBpmProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * 嵌入式引擎实现自动配置
 * <p>
 * 依赖 camunda-bpm-spring-boot-starter 自动配置的引擎服务，注册全套 SPI 实现。
 *
 * @author zengAlt
 */
@AutoConfiguration(before = OperatonBpmAutoConfiguration.class)
@ImportRuntimeHints(OperatonRuntimeHints.class)
@ComponentScan(basePackages = "com.github.zeng.alt.camunda.engine.embedded")
public class EmbeddedEngineAutoConfiguration {

    /** 使用具体返回类型，让 Spring AOT 识别 Operaton 2.2 指标配置的 @PostConstruct 回调。 */
    @Bean
    @ConditionalOnMissingBean(OperatonMetricsConfiguration.class)
    public DefaultMetricsConfiguration operatonMetricsConfiguration(OperatonBpmProperties properties) {
        return new DefaultMetricsConfiguration(properties);
    }
}
