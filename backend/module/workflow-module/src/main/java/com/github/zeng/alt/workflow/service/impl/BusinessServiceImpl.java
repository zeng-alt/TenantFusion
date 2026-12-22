package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.workflow.entity.BusinessEntity;
import com.github.zeng.alt.workflow.mapper.BusinessMapper;
import com.github.zeng.alt.workflow.model.BusinessCreateCmd;
import com.github.zeng.alt.workflow.model.BusinessUpdateCmd;
import com.github.zeng.alt.workflow.model.BusinessVO;
import com.github.zeng.alt.workflow.model.FormConfigCreateCmd;
import com.github.zeng.alt.workflow.model.FormConfigVO;
import com.github.zeng.alt.workflow.repository.BusinessRepository;
import com.github.zeng.alt.workflow.repository.FormConfigRepository;
import com.github.zeng.alt.workflow.service.BusinessService;
import com.github.zeng.alt.workflow.service.FormConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.log.LogMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 业务服务实现
 *
 * @author zengAlt
 */
@CommonsLog
@Service
@RequiredArgsConstructor
public class BusinessServiceImpl implements BusinessService {

    private final BusinessRepository businessRepository;
    private final FormConfigRepository formConfigRepository;
    private final FormConfigService formConfigService;
    private final BusinessMapper businessMapper;

    @Override
    @Transactional(readOnly = true)
    public List<BusinessVO> list() {
        return toVOList(businessRepository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BusinessVO> tree() {
        return buildTree(toVOList(businessRepository.findAll()));
    }

    @Override
    @Transactional(readOnly = true)
    public BusinessVO getDetail(Long id) {
        return toVO(getRequiredEntity(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessVO create(BusinessCreateCmd cmd) {
        if (businessRepository.existsByCode(cmd.getCode())) {
            throw new BaseException("业务编码已存在: " + cmd.getCode());
        }
        validateParent(cmd.getParentId(), null);
        final BusinessEntity entity = businessMapper.toEntity(cmd);
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        final BusinessEntity saved = businessRepository.save(entity);
        log.info(LogMessage.format("创建业务 code=%s, id=%s", saved.getCode(), saved.getBusinessId()));
        return toVO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessVO update(Long id, BusinessUpdateCmd cmd) {
        final BusinessEntity entity = getRequiredEntity(id);
        validateParent(cmd.getParentId(), id);
        // parentId / formConfigId 允许置空（移动为根节点 / 解除表单关联），故显式赋值
        entity.setParentId(cmd.getParentId());
        entity.setFormConfigId(cmd.getFormConfigId());
        businessMapper.merge(cmd, entity);
        final BusinessEntity saved = businessRepository.save(entity);
        log.info(LogMessage.format("更新业务 code=%s, id=%s", saved.getCode(), id));
        return toVO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        getRequiredEntity(id);
        if (businessRepository.existsByParentId(id)) {
            throw new BaseException("存在子业务，无法删除");
        }
        businessRepository.deleteById(id);
        log.info(LogMessage.format("删除业务 id=%s", id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessVO createAndBindFormConfig(Long id, FormConfigCreateCmd cmd) {
        final BusinessEntity entity = getRequiredEntity(id);
        // 复用配置表单创建逻辑，自动生成 v1 草稿版本
        final FormConfigVO config = formConfigService.create(cmd);
        entity.setFormConfigId(config.getFormConfigId());
        final BusinessEntity saved = businessRepository.save(entity);
        log.info(LogMessage.format("创建并关联配置表单 businessId=%s, formConfigId=%s, code=%s",
                id, config.getFormConfigId(), config.getCode()));
        return toVO(saved);
    }

    private void validateParent(Long parentId, Long businessId) {
        final var visited = new HashSet<Long>();
        Long ancestorId = parentId;
        while (ancestorId != null) {
            if (ancestorId.equals(businessId)) {
                throw new BaseException("父业务不能是自己或自己的下级业务");
            }
            if (!visited.add(ancestorId)) {
                throw new BaseException("上级业务已存在循环引用");
            }
            final Long id = ancestorId;
            final var parent = businessRepository.findById(id)
                    .getOrElseThrow(() -> new BaseException("父业务不存在: " + id));
            if (businessId == null) {
                return;
            }
            ancestorId = parent.getParentId();
        }
    }

    private List<BusinessVO> toVOList(List<BusinessEntity> entities) {
        final Map<Long, String> configNameMap = loadConfigNameMap(entities);
        return entities.stream()
                .sorted(Comparator.comparing(BusinessEntity::getSortOrder,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(entity -> {
                    BusinessVO vo = businessMapper.toVO(entity);
                    Long configId = entity.getFormConfigId();
                    vo.setFormConfigName(configId == null ? null : configNameMap.get(configId));
                    return vo;
                })
                .toList();
    }

    private BusinessVO toVO(BusinessEntity entity) {
        final BusinessVO vo = businessMapper.toVO(entity);
        if (entity.getFormConfigId() != null) {
            vo.setFormConfigName(formConfigRepository.findById(entity.getFormConfigId())
                    .map(config -> config.getName())
                    .getOrElse((String) null));
        }
        return vo;
    }

    private Map<Long, String> loadConfigNameMap(List<BusinessEntity> entities) {
        final List<Long> configIds = entities.stream()
                .map(BusinessEntity::getFormConfigId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (configIds.isEmpty()) {
            return Map.of();
        }
        return formConfigRepository.findByIdIn(configIds).stream()
                .collect(Collectors.toMap(
                        config -> config.getId(),
                        config -> config.getName(),
                        (a, b) -> a));
    }

    /**
     * 输入已按 sortOrder 排序，按遍历顺序挂接即可保持同级有序。
     */
    private List<BusinessVO> buildTree(List<BusinessVO> vos) {
        final var byId = vos.stream()
                .collect(Collectors.toMap(BusinessVO::getBusinessId, Function.identity()));
        final List<BusinessVO> roots = new ArrayList<>();
        for (BusinessVO vo : vos) {
            final var parent = byId.get(vo.getParentId());
            if (parent == null) {
                roots.add(vo);
                continue;
            }
            if (parent.getChildren() == null) {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(vo);
        }
        return roots;
    }

    private BusinessEntity getRequiredEntity(Long id) {
        return businessRepository.findById(id)
                .getOrElseThrow(() -> new BaseException("业务不存在: " + id));
    }
}
