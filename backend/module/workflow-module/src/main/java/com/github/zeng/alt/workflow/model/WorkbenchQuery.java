package com.github.zeng.alt.workflow.model;

import lombok.Getter;
import lombok.Setter;

/**
 * 已办和抄送按流程快照过滤。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Getter
@Setter
public class WorkbenchQuery extends WorkflowPageQuery {
    private String name;
    private String businessKey;
    private String initiator;
    private String action;
}
