package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoricTaskInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoryApi;
import com.github.zeng.alt.workflow.entity.ApprovalLogEntity;
import com.github.zeng.alt.workflow.model.WorkbenchQuery;
import com.github.zeng.alt.workflow.mapper.WorkbenchMapper;
import com.github.zeng.alt.workflow.model.ApprovalLogVO;
import com.github.zeng.alt.workflow.repository.ApprovalLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 将办理动作与引擎旧任务合并；撤回、删除或退回产生的取消记录不算同意。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class WorkbenchQueryService {
    private static final int BATCH_SIZE = 200;
    private final WorkbenchMapper mapper;
    private final HistoryApi history;
    private final WorkflowAccessService access;
    private final ApprovalLogRepository logs;

    public PageRestResponse<ApprovalLogVO> done(WorkbenchQuery query) {
        final String actor = WorkflowIdentity.user();
        final var rows = new ArrayList<>(logs.findByActorAndActionIn(actor, ApprovalJournal.HANDLED));
        if (!StringUtils.hasText(query.getAction()) || "completed".equals(query.getAction())) {
            final var known = rows.stream().filter(row -> Set.of("approve", "return", "reject").contains(row.getAction()))
                    .map(ApprovalLogEntity::getTaskId).collect(Collectors.toSet());
            addHistory(rows, known, actor);
        }
        return page(rows, query);
    }

    private void addHistory(List<ApprovalLogEntity> rows, Set<String> known, String actor) {
        final String tenant = WorkflowIdentity.tenant();
        int offset = 0;
        while (true) {
            final var tasks = history.completedBy(tenant, actor, offset, BATCH_SIZE);
            final var missing = tasks.stream().filter(task -> !known.contains(task.getId()))
                    .filter(task -> task.getDeleteReason() == null || "completed".equalsIgnoreCase(task.getDeleteReason()))
                    .filter(task -> task.getProcessInstanceId() != null).toList();
            if (!missing.isEmpty()) {
                final var ids = missing.stream().map(HistoricTaskInfo::getProcessInstanceId).distinct().toList();
                final var byId = history.listProcessInstances(ids, tenant).stream()
                        .collect(Collectors.toMap(HistoricProcessInstanceInfo::getId, Function.identity()));
                missing.stream().filter(task -> byId.containsKey(task.getProcessInstanceId()))
                        .map(task -> ApprovalJournal.historical(task, byId.get(task.getProcessInstanceId())))
                        .forEach(rows::add);
            }
            if (tasks.size() < BATCH_SIZE) {
                return;
            }
            offset += BATCH_SIZE;
        }
    }

    public PageRestResponse<ApprovalLogVO> copied(WorkbenchQuery query) {
        return page(logs.findByTargetAndAction(WorkflowIdentity.user(), "copy"), query);
    }

    public List<ApprovalLogVO> timeline(String id) {
        access.participant(id);
        return logs.findByProcessInstanceIdOrderByOccurredAtAscIdAsc(id).stream().map(mapper::toVO).toList();
    }

    private PageRestResponse<ApprovalLogVO> page(List<ApprovalLogEntity> rows, WorkbenchQuery query) {
        final var filtered = rows.stream().filter(row -> matches(row.getProcessDefinitionName(), query.getName()))
                .filter(row -> matches(row.getBusinessKey(), query.getBusinessKey()))
                .filter(row -> matches(row.getInitiator(), query.getInitiator()))
                .filter(row -> !StringUtils.hasText(query.getAction()) || query.getAction().equals(row.getAction()))
                .sorted(Comparator.comparing(ApprovalLogEntity::getOccurredAt).reversed()
                        .thenComparing(ApprovalLogEntity::getTaskId)).toList();
        final int size = query.getPageSize();
        final int page = query.getPageNo();
        return PageRestResponse.of(filtered.stream().skip(PageQuery.offset(page, size)).limit(size).map(mapper::toVO).toList(),
                filtered.size(), size, page);
    }

    private boolean matches(String value, String keyword) {
        return !StringUtils.hasText(keyword) || Objects.toString(value, "").contains(keyword.trim());
    }
}
