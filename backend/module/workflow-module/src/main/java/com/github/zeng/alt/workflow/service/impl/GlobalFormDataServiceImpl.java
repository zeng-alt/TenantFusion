package com.github.zeng.alt.workflow.service.impl;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.workflow.entity.GlobalFormDataEntity;
import com.github.zeng.alt.workflow.model.GlobalFormDataQuery;
import com.github.zeng.alt.workflow.model.GlobalFormDataSubmitCmd;
import com.github.zeng.alt.workflow.model.GlobalFormDataVO;
import com.github.zeng.alt.workflow.model.GlobalFormDefinitionVO;
import com.github.zeng.alt.workflow.repository.GlobalFormDataRepository;
import com.github.zeng.alt.workflow.service.GlobalFormDataService;
import com.github.zeng.alt.workflow.service.GlobalFormResolver;
import com.github.zeng.alt.workflow.service.WorkflowFormXss;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 流程全局表单数据服务实现
 *
 * @author zengAlt
 */
@CommonsLog
@Service
@RequiredArgsConstructor
public class GlobalFormDataServiceImpl implements GlobalFormDataService {

    private final GlobalFormDataRepository globalFormDataRepository;
    private final ObjectMapper objectMapper;
    private final GlobalFormResolver definitions;
    private final WorkflowFormXss formXss;

    @Override
    @Transactional(readOnly = true)
    public PageRestResponse<GlobalFormDataVO> page(GlobalFormDataQuery query) {
        Predicate predicate = buildPredicate(query);
        Sort sort = Sort.by(Sort.Direction.fromOptionalString(query.getOrder()).orElse(Sort.Direction.DESC),
                query.getSort());
        Page<GlobalFormDataEntity> pageResult = globalFormDataRepository.findAll(predicate,
                PageRequest.of(query.getPageNo() - 1, query.getPageSize(), sort));
        List<GlobalFormDataVO> vos = pageResult.getContent().stream()
                .map(entity -> GlobalFormDataVO.from(entity, objectMapper)).toList();
        return PageRestResponse.of(vos, pageResult.getTotalElements(), query.getPageSize(), query.getPageNo());
    }

    private Predicate buildPredicate(GlobalFormDataQuery query) {
        BooleanBuilder builder = new BooleanBuilder();
        com.github.zeng.alt.workflow.entity.QGlobalFormDataEntity q =
                com.github.zeng.alt.workflow.entity.QGlobalFormDataEntity.globalFormDataEntity;
        if (StringUtils.hasText(query.getWorkflowCode())) {
            builder.and(q.workflowCode.containsIgnoreCase(query.getWorkflowCode()));
        }
        if (StringUtils.hasText(query.getProcessInstanceId())) {
            builder.and(q.processInstanceId.containsIgnoreCase(query.getProcessInstanceId()));
        }
        return builder;
    }

    @Override
    @Transactional
    public GlobalFormDataVO initialize(String processInstanceId, String workflowCode, GlobalFormDefinitionVO definition) {
        GlobalFormDataEntity entity = globalFormDataRepository
                .findFirstByProcessInstanceIdOrderByLastModifiedDateDesc(processInstanceId)
                .orElseGet(GlobalFormDataEntity::new);
        entity.setProcessInstanceId(processInstanceId);
        entity.setWorkflowCode(workflowCode);
        entity.setData("{}");
        entity.setDefinition(serializeDefinition(definition));
        entity.setSubmittedDate(LocalDateTime.now());
        GlobalFormDataEntity saved = globalFormDataRepository.save(entity);
        log.info("初始化全局表单数据: processInstanceId=" + processInstanceId + ", workflowCode=" + workflowCode);
        return GlobalFormDataVO.from(saved, objectMapper);
    }

    @Override
    @Transactional
    public GlobalFormDataVO submit(GlobalFormDataSubmitCmd cmd) {
        GlobalFormDataEntity entity = globalFormDataRepository
                .findFirstByProcessInstanceIdOrderByLastModifiedDateDesc(cmd.getProcessInstanceId())
                .orElseGet(GlobalFormDataEntity::new);
        entity.setProcessInstanceId(cmd.getProcessInstanceId());
        entity.setWorkflowCode(cmd.getWorkflowCode());
        entity.setData(serializeData(cmd.getData(), richFields(readDefinition(entity.getDefinition()))));
        entity.setSubmittedDate(LocalDateTime.now());
        GlobalFormDataEntity saved = globalFormDataRepository.save(entity);
        log.info("提交全局表单数据: processInstanceId=" + saved.getProcessInstanceId()
                + ", id=" + saved.getGlobalFormDataId());
        return GlobalFormDataVO.from(saved, objectMapper);
    }

    @Override
    @Transactional(readOnly = true)
    public GlobalFormDataVO getByProcessInstanceId(String processInstanceId) {
        return globalFormDataRepository
                .findFirstByProcessInstanceIdOrderByLastModifiedDateDesc(processInstanceId)
                .map(entity -> {
                    final GlobalFormDataVO view = GlobalFormDataVO.from(entity, objectMapper);
                    view.setData(formXss.cleanForDisplay(view.getData(), richFields(view.getDefinition())));
                    return view;
                })
                .orElse(null);
    }

    private Set<String> richFields(JsonNode snapshot) {
        if (snapshot == null || !"CAMUNDA".equals(snapshot.path("type").asString())) {
            return Set.of();
        }
        return definitions.findTemplateDefinition(
                snapshot.path("formRef").asString(),
                snapshot.path("formRefBinding").asString(),
                snapshot.path("formRefVersion").asString())
                .map(formXss::richFields)
                .getOrElse(Set.of());
    }

    private JsonNode readDefinition(String definition) {
        return definition == null ? objectMapper.getNodeFactory().nullNode() : objectMapper.readTree(definition);
    }

    /**
     * 将全局表单定义快照序列化为字符串存储
     *
     * @param definition 全局表单定义快照
     * @return 规范化后的 JSON 字符串
     */
    private String serializeDefinition(GlobalFormDefinitionVO definition) {
        if (definition == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(definition);
        } catch (JacksonException e) {
            log.warn("序列化全局表单定义失败: " + definition.getType(), e);
            return null;
        }
    }

    /**
     * 将字段值 JSON 序列化为字符串存储
     *
     * @param data 字段值（JSON 字符串）
     * @return 规范化后的 JSON 字符串
     */
    private String serializeData(String data, Set<String> richFields) {
        if (data == null || data.isBlank()) {
            throw new BaseException("表单数据不能为空");
        }
        try {
            final JsonNode clean = formXss.readInput(objectMapper.readTree(data), richFields);
            return objectMapper.writeValueAsString(clean);
        } catch (JacksonException e) {
            throw new BaseException("表单数据不是合法的 JSON: " + e.getOriginalMessage());
        }
    }
}
