package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.workflow.entity.StartDraftEntity;
import com.github.zeng.alt.workflow.model.StartDraftCmd;
import com.github.zeng.alt.workflow.repository.StartDraftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发起页的个人草稿不创建引擎实例。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class StartDraftService {
    private final StartDraftRepository drafts;
    private final ObjectMapper json;

    public List<StartDraftEntity> list() {
        return drafts.findByCreatorOrderBySavedAtDesc(WorkflowIdentity.user());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(StartDraftCmd cmd) {
        final String user = WorkflowIdentity.user();
        if (!json.readTree(cmd.payload()).isObject()) {
            throw new BaseException("无效的申请草稿");
        }
        final var row = cmd.id() == null ? new StartDraftEntity()
                : drafts.findByIdAndCreator(cmd.id(), user).getOrElseThrow(() -> new BaseException("草稿不可用"));
        row.setCreator(user);
        row.setTitle(cmd.title());
        row.setPayload(cmd.payload());
        row.setSavedAt(LocalDateTime.now());
        return drafts.save(row).getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        drafts.findByIdAndCreator(id, WorkflowIdentity.user()).forEach(drafts::delete);
    }
}
