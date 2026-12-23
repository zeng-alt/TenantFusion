package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.workflow.entity.AssignmentEntity;
import com.github.zeng.alt.workflow.model.AssignmentCmd;
import com.github.zeng.alt.workflow.repository.AssignmentRepository;
import com.github.zeng.alt.workflow.service.AssigneeResolver;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 发起时固定组织关系，代理则按任务到达时间生效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AssignmentService {
    private final AssignmentRepository rules;
    private final WorkflowDirectory directory;
    private final AuthHelper auth;
    private final ObjectProvider<AssigneeResolver> resolvers;

    public Map<String, Object> variables(Map<String, Object> values) {
        final String actor = WorkflowIdentity.user();
        final var variables = ProcessInstanceOwnership.variablesForStart(values);
        rules.findByKindAndPrincipal("manager", actor)
                .forEach(row -> variables.put("__wfManager", row.getSubstitute()));
        Option.of(variables.get(ProcessInstanceOwnership.DEPARTMENT))
                .flatMap(dept -> rules.findByKindAndPrincipal("department", "dept:" + dept))
                .forEach(row -> variables.put("__wfDepartmentLeader", row.getSubstitute()));
        resolvers.orderedStream().forEach(resolver ->
                resolver.resolve(actor, Collections.unmodifiableMap(variables)).forEach((name, user) -> {
                    if (!name.matches("[a-zA-Z][a-zA-Z0-9_]*") || !StringUtils.hasText(user)) {
                        throw new BaseException("无效的自定义审批人");
                    }
                    variables.putIfAbsent("__wf_" + name, user);
                }));
        return variables;
    }

    public List<AssignmentEntity> list(String kind) {
        if ("proxy".equals(kind)) {
            return rules.findByKindAndPrincipalOrderByStartsAtDesc(kind, WorkflowIdentity.user());
        }
        requireAdmin(kind);
        return rules.findByKind(kind);
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(AssignmentCmd cmd) {
        final String user = WorkflowIdentity.user();
        final boolean proxy = "proxy".equals(cmd.kind());
        if (!proxy) {
            requireAdmin(cmd.kind());
        }
        final String principal = proxy ? user : directory.require(
                "department".equals(cmd.kind()) ? "departments" : "users", cmd.principal());
        final var existing = rules.findByKindAndPrincipal(cmd.kind(), principal);
        if (!StringUtils.hasText(cmd.substitute())) {
            existing.forEach(rules::delete);
            return;
        }
        final String target = directory.require("users", cmd.substitute());
        if (principal.equals(target)) {
            throw new BaseException("不能选择本人");
        }
        if (proxy && (cmd.startsAt() == null || cmd.endsAt() == null || !cmd.startsAt().isBefore(cmd.endsAt())
                || !cmd.endsAt().isAfter(LocalDateTime.now()))) {
            throw new BaseException("请选择有效的代理时间范围");
        }
        final var rule = existing.getOrElse(AssignmentEntity::new);
        rule.setKind(cmd.kind());
        rule.setPrincipal(principal);
        rule.setSubstitute(target);
        rule.setStartsAt(cmd.startsAt());
        rule.setEndsAt(cmd.endsAt());
        rules.save(rule);
    }

    private void requireAdmin(String kind) {
        if (!Set.of("department", "manager").contains(kind) || !auth.hasAdmin()) {
            throw new BaseException("仅管理员可以设置组织审批关系");
        }
    }
}
