package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.camunda.engine.api.decision.DecisionCatalog;
import com.github.zeng.alt.camunda.engine.api.deploy.DelegateCatalog;
import com.github.zeng.alt.camunda.engine.api.repository.ProcessDefinitionApi;
import com.github.zeng.alt.camunda.engine.api.repository.ProcessDefinitionQuery;
import com.github.zeng.alt.workflow.config.WorkflowOptionsProperties;
import com.github.zeng.alt.workflow.model.FormTemplateVersionStatus;
import com.github.zeng.alt.workflow.repository.FormTemplateRepository;
import com.github.zeng.alt.workflow.repository.FormTemplateVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * 设计器组件的数据源，部署版本与草稿版本分开读取。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DesignerCatalogService {
    private final ProcessDefinitionApi definitions;
    private final DecisionCatalog decisions;
    private final FormTemplateRepository forms;
    private final FormTemplateVersionRepository versions;
    private final ObjectProvider<DelegateCatalog> delegates;
    private final WorkflowOptionsProperties options;

    /**
     * @param value 资源编号
     * @param label 资源名
     * @param version 可用版本
     */
    public record Entry(String value, String label, String version) { }

    public Map<String, List<Entry>> list() {
        final String tenant = WorkflowIdentity.tenant();
        final var registered = delegates.orderedStream().flatMap(c -> c.entries().entrySet().stream()).toList();
        final var expressions = registered.stream().map(Map.Entry::getKey).toList();
        return Map.of(
                "processes", processes(tenant),
                "decisions", decisions.list(tenant).stream()
                        .map(d -> new Entry(d.key(), d.name(), d.version().toString())).toList(),
                "forms", formRefs(),
                "classes", options(registered.stream().map(Map.Entry::getValue).toList(), options.classes()),
                "delegates", options(expressions, options.delegates()),
                "topics", options(List.of(), options.topics()),
                "keys", options(List.of(), options.formKeys())
        );
    }

    private List<Entry> processes(String tenant) {
        final var entries = new ArrayList<Entry>();
        int page = 1;
        while (true) {
            final var query = ProcessDefinitionQuery.builder().tenantId(tenant).suspended(false)
                    .pageNo(page++).pageSize(100).build();
            final var result = definitions.query(query).getData();
            result.getPageData().stream().filter(d -> tenant.equals(d.getTenantId()))
                    .map(d -> new Entry(d.getKey(), d.getName(), d.getVersion().toString())).forEach(entries::add);
            if (result.getPageData().isEmpty() || (long) (page - 1) * 100 >= result.getTotal()) {
                return List.copyOf(entries);
            }
        }
    }

    private List<Entry> formRefs() {
        final var published = versions.findByStatus(FormTemplateVersionStatus.PUBLISHED);
        final var byId = published.stream().collect(java.util.stream.Collectors.groupingBy(v -> v.getFormTemplateId()));
        return forms.findByFormTemplateIdIn(byId.keySet()).stream()
                .flatMap(form -> byId.get(form.getFormTemplateId()).stream()
                        .map(v -> new Entry(form.getCode(), form.getName(), v.getVersion().toString()))).toList();
    }

    private List<Entry> options(List<String> active, List<String> configured) {
        return Stream.concat(active.stream(), Objects.requireNonNullElse(configured, List.<String>of()).stream())
                .distinct().sorted().map(name -> new Entry(name, name, "")).toList();
    }
}
