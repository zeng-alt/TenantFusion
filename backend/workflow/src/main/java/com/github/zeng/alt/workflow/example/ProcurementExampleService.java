package com.github.zeng.alt.workflow.example;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.workflow.model.BusinessCreateCmd;
import com.github.zeng.alt.workflow.model.FormConfigCreateCmd;
import com.github.zeng.alt.workflow.model.FormConfigSaveDraftCmd;
import com.github.zeng.alt.workflow.model.FormTemplateCreateCmd;
import com.github.zeng.alt.workflow.model.FormTemplateSaveDraftCmd;
import com.github.zeng.alt.workflow.model.WorkflowCreateCmd;
import com.github.zeng.alt.workflow.model.WorkflowSaveDraftCmd;
import com.github.zeng.alt.workflow.repository.FormTemplateRepository;
import com.github.zeng.alt.workflow.service.BusinessService;
import com.github.zeng.alt.workflow.service.FormConfigService;
import com.github.zeng.alt.workflow.service.FormTemplateService;
import com.github.zeng.alt.workflow.service.WorkflowService;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static com.github.zeng.alt.workflow.example.ProcurementExampleHandler.APPLICATION;
import static com.github.zeng.alt.workflow.example.ProcurementExampleHandler.BUSINESS;
import static com.github.zeng.alt.workflow.example.ProcurementExampleHandler.PROCESS;

/**
 * 通过业务服务发布采购示例的申请表、节点表单、共享台账和 BPMN。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "alt.workflow.examples", name = "enabled", havingValue = "true")
public class ProcurementExampleService {
    private final BusinessService businesses;
    private final FormConfigService configs;
    private final FormTemplateService forms;
    private final FormTemplateRepository templates;
    private final WorkflowService workflows;
    private final ObjectMapper mapper;

    @Transactional(rollbackFor = Exception.class)
    public void publish() {
        final JsonNode definitions = mapper.readTree(resource("templates.json"));
        if (definitions.valueStream().anyMatch(form -> templates.existsByCode(form.required("id").asString()))) {
            log.warn("跳过采购示例初始化，已有同编码动态表单 workflowKey={}", PROCESS);
            return;
        }
        publishApplication();
        definitions.forEach(this::publishTemplate);
        final var process = new WorkflowCreateCmd();
        process.setWorkflowKey(PROCESS);
        process.setWorkflowName("设备采购与验收（示例）");
        process.setCategory(BUSINESS);
        process.setDescription("技术和预算并行审核，预算达到 2 万元需比价及终审。申请人验收，退换后重新验收，合格后登记资产。");
        final var draft = new WorkflowSaveDraftCmd();
        draft.setBpmnXml(resource("purchase.bpmn"));
        workflows.saveDraftAndPublish(workflows.create(process).getWorkflowId(), draft);
    }

    private void publishApplication() {
        final var config = new FormConfigCreateCmd();
        config.setCode(APPLICATION);
        config.setName("设备采购申请单（示例）");
        config.setCategory(BUSINESS);
        final Long id = configs.create(config).getFormConfigId();
        configs.saveAndPublish(id, mapper.readValue(resource("application.json"), FormConfigSaveDraftCmd.class));

        final var business = new BusinessCreateCmd();
        business.setName("设备采购（示例）");
        business.setCode(BUSINESS);
        business.setFormConfigId(id);
        businesses.create(business);
    }

    private void publishTemplate(JsonNode definition) {
        final var form = new FormTemplateCreateCmd();
        form.setCode(definition.required("id").asString());
        form.setName(definition.required("name").asString());
        form.setCategory(BUSINESS);
        final var draft = new FormTemplateSaveDraftCmd();
        draft.setDefinition(definition.toString());
        forms.saveAndPublish(forms.create(form).getFormTemplateId(), draft);
    }

    private String resource(String name) {
        return Try.of(() -> new ClassPathResource("workflow-examples/" + name).getContentAsString(StandardCharsets.UTF_8))
                .getOrElseThrow(error -> new BaseException("无法读取设备采购示例资源 " + name, error));
    }
}
