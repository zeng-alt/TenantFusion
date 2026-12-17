package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.domain.event.DataPermissionRulesChangedEvent;
import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleAccess;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleGrantService;
import com.github.zeng.alt.admin.domain.port.repository.DataPermissionRuleRepository;
import com.github.zeng.alt.admin.domain.service.DataPermissionRuleValidationService;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 在当前租户的写入事务中创建、调整和删除数据权限规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DataPermissionRuleCommandHandler {
    private static final String MISSING_RULE = "数据权限规则不存在";
    private final DataPermissionRuleRepository rules;
    private final DataPermissionRuleAccess access;
    private final DataPermissionRuleGrantService grants;
    private final DataPermissionRuleValidationService validation;
    private final ApplicationEventPublisher events;

    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRule> create(DataPermissionRuleCmd command) {
        final String tenant = access.requireTenant();
        return validation.validate(tenant, command, Option.none())
                .map(validated -> save(DataPermissionRule.create(tenant, validated.target(), validated.scope(),
                        command.enabled()), validated.roleId()))
                .peek(saved -> publishChanges(tenant, saved.target()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRule> update(Long id, DataPermissionRuleCmd command) {
        final String tenant = access.requireTenant();
        return rules.findById(tenant, id).toEither(MISSING_RULE)
                .flatMap(previous -> validation.validate(tenant, command, previous.id())
                        .map(validated -> save(previous.change(validated.target(), validated.scope(), command.enabled()),
                                validated.roleId()))
                        .peek(saved -> publishChanges(tenant, previous.target(), saved.target())));
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Boolean> delete(Long id) {
        final String tenant = access.requireTenant();
        return rules.findById(tenant, id).toEither(MISSING_RULE).map(rule -> {
            rules.delete(rule);
            publishChanges(tenant, rule.target());
            return true;
        });
    }

    private DataPermissionRule save(DataPermissionRule rule, Long roleId) {
        if (rule.enabled()) {
            grants.grant(rule.tenant(), rule.target(), roleId);
        }
        return rules.save(rule);
    }

    private void publishChanges(String tenant, DataPermissionRuleTarget... targets) {
        events.publishEvent(new DataPermissionRulesChangedEvent(tenant, Set.copyOf(List.of(targets))));
    }
}
