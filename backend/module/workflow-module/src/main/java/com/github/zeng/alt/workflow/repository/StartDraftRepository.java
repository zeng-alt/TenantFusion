package com.github.zeng.alt.workflow.repository;

import com.github.zeng.alt.workflow.entity.StartDraftEntity;
import io.vavr.control.Option;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 按发起人隔离申请草稿。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface StartDraftRepository extends JpaRepository<StartDraftEntity, Long> {
    List<StartDraftEntity> findByCreatorOrderBySavedAtDesc(String creator);
    Option<StartDraftEntity> findByIdAndCreator(Long id, String creator);
}
