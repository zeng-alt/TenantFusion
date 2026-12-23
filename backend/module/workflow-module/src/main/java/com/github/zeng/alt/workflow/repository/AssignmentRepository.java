package com.github.zeng.alt.workflow.repository;

import com.github.zeng.alt.workflow.entity.AssignmentEntity;
import io.vavr.control.Option;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 组织关系与代理设置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AssignmentRepository extends JpaRepository<AssignmentEntity, Long> {
    Option<AssignmentEntity> findByKindAndPrincipal(String kind, String principal);
    List<AssignmentEntity> findByKind(String kind);
    List<AssignmentEntity> findByKindAndPrincipalOrderByStartsAtDesc(String kind, String principal);
}
