package com.github.zeng.alt.camunda.engine.embedded.decision;

import com.github.zeng.alt.camunda.engine.api.decision.DecisionCatalog;
import org.operaton.bpm.engine.RepositoryService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 从本地引擎读取决策目录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
public class EmbeddedDecisionCatalog implements DecisionCatalog {
    private final RepositoryService repository;

    public EmbeddedDecisionCatalog(RepositoryService repository) {
        this.repository = repository;
    }

    @Override
    public List<Decision> list(String tenant) {
        return repository.createDecisionDefinitionQuery().tenantIdIn(tenant).list().stream()
                .map(d -> new Decision(d.getKey(), d.getName(), d.getVersion())).toList();
    }
}
