package com.github.zeng.alt.workflow.mapper;

import com.github.zeng.alt.workflow.entity.ApprovalLogEntity;
import com.github.zeng.alt.workflow.model.ApprovalLogVO;
import com.github.zeng.alt.workflow.entity.AssignmentEntity;
import com.github.zeng.alt.workflow.model.AssignmentVO;
import com.github.zeng.alt.workflow.entity.StartDraftEntity;
import com.github.zeng.alt.workflow.model.StartDraftVO;
import org.mapstruct.Mapper;

/**
 * 工作台只输出页面需要的字段，雪花 ID 按字符串传输。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface WorkbenchMapper {
    ApprovalLogVO toVO(ApprovalLogEntity row);

    AssignmentVO toVO(AssignmentEntity row);

    StartDraftVO toVO(StartDraftEntity row);
}
