package com.github.zeng.alt.workflow.repository;

import com.github.zeng.alt.workflow.entity.ApprovalLogEntity;
import io.vavr.control.Option;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;

/**
 * 租户内流程操作记录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface ApprovalLogRepository extends JpaRepository<ApprovalLogEntity, Long>,
        JpaSpecificationExecutor<ApprovalLogEntity> {
    boolean existsByProcessInstanceIdAndActor(String id, String actor);
    boolean existsByProcessInstanceIdAndTarget(String id, String target);

    List<ApprovalLogEntity> findByProcessInstanceIdOrderByOccurredAtAscIdAsc(String id);

    Option<ApprovalLogEntity> findFirstByTaskIdAndActionInOrderByOccurredAtDescIdDesc(
            String taskId, Collection<String> actions
    );

    List<ApprovalLogEntity> findByActorAndActionIn(String actor, Collection<String> actions);
    List<ApprovalLogEntity> findByTargetAndAction(String target, String action);
}
