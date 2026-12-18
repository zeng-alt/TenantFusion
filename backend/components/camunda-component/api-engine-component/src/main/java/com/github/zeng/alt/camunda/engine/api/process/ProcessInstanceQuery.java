package com.github.zeng.alt.camunda.engine.api.process;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 流程实例查询
 *
 * @author zengAlt
 */
@Data
@Builder
public class ProcessInstanceQuery implements Serializable {

    private String processInstanceId;
    private String processDefinitionKey;
    private String businessKey;
    private Boolean suspended;
    private String tenantId;
    @Builder.Default
    private Map<String, List<Object>> anyVariableMatches = Map.of();
    @Builder.Default
    private Integer pageNo = 1;
    @Builder.Default
    private Integer pageSize = 10;
}
