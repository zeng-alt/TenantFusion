package com.github.zeng.alt.workflow.example;

import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.workflow.repository.BusinessRepository;
import com.github.zeng.alt.workflow.repository.FormConfigRepository;
import com.github.zeng.alt.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.stereotype.Component;

/**
 * 在业务表和引擎完成初始化后，为 master 创建一次设备采购示例。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ImportRuntimeHints(ProcurementExampleRuntimeHints.class)
@ConditionalOnProperty(prefix = "alt.workflow.examples", name = "enabled", havingValue = "true")
public class ProcurementExampleHandler implements ApplicationRunner {
    static final String PROCESS = "demo_equipment_purchase";
    static final String BUSINESS = "demo_procurement";
    static final String APPLICATION = "demo_purchase_application";

    private final WorkflowRepository workflows;
    private final BusinessRepository businesses;
    private final FormConfigRepository configs;
    private final ProcurementExampleService examples;

    @Override
    public void run(ApplicationArguments args) {
        // 在开启事务前建立租户路由，避免在请求外写入默认库的其他租户。
        TenantContextHolder.switchTenant("master");
        try {
            if (workflows.existsByWorkflowKey(PROCESS)) {
                return;
            }
            if (businesses.existsByCode(BUSINESS) || configs.existsByCode(APPLICATION)) {
                log.warn("跳过采购示例初始化，已有同编码业务或申请表单 workflowKey={}", PROCESS);
                return;
            }
            examples.publish();
        } finally {
            TenantContextHolder.clear();
        }
    }
}
