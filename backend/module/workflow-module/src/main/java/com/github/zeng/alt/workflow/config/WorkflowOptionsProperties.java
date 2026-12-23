package com.github.zeng.alt.workflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 设计器允许选择的服务与前端资源。
 *
 * @param topics 已注册的外部任务主题
 * @param formKeys 应用提供的表单资源路径
 * @param delegates 远程引擎声明的表达式名称
 * @param classes 远程引擎登记的类名
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConfigurationProperties("alt.workflow.designer")
public record WorkflowOptionsProperties(
    List<String> topics,
    List<String> formKeys,
    List<String> delegates,
    List<String> classes
) {
}
