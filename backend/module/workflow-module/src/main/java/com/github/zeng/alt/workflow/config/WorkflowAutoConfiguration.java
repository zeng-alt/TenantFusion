package com.github.zeng.alt.workflow.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 工作流模块自动配置
 *
 * @author zengAlt
 */
@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(WorkflowOptionsProperties.class)
@ComponentScan(basePackages = "com.github.zeng.alt.workflow")
public class WorkflowAutoConfiguration {


}
