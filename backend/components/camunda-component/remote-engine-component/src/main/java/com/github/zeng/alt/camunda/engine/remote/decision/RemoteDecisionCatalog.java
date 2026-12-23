package com.github.zeng.alt.camunda.engine.remote.decision;

import com.github.zeng.alt.camunda.engine.api.decision.DecisionCatalog;
import lombok.RequiredArgsConstructor;
import org.camunda.community.rest.client.api.DecisionDefinitionApiClient;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 通过 Camunda REST 客户端读取租户决策。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class RemoteDecisionCatalog implements DecisionCatalog {
    private final DecisionDefinitionApiClient client;

    @Override
    public List<Decision> list(String tenant) {
        return client.getDecisionDefinitions(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null,
                tenant, false, false, null, null
        ).getBody().stream().map(d -> new Decision(d.getKey(), d.getName(), d.getVersion())).toList();
    }
}
