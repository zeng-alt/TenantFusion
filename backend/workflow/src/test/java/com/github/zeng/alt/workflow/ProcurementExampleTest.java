package com.github.zeng.alt.workflow;

import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.workflow.example.ProcurementExampleHandler;
import com.github.zeng.alt.workflow.model.ApprovalCmd;
import com.github.zeng.alt.workflow.model.StartByProcessDefinitionCmd;
import com.github.zeng.alt.workflow.service.WorkflowStarterService;
import com.github.zeng.alt.workflow.service.impl.ApprovalService;
import com.github.zeng.alt.workflow.service.TaskFormResolver;
import com.github.zeng.alt.workflow.service.WorkflowHistoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.operaton.bpm.engine.ProcessEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import com.github.zeng.alt.notification.NotificationTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.aot.DisabledInAotMode;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 在独立数据库初始化采购示例，按真实办理身份验证两条分支。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Tag("docker")
@EnabledIfEnvironmentVariable(named = "SECURITY_DOCKER_TESTS", matches = "true")
@ActiveProfiles("upgrade-test")
@DisabledInAotMode("开发示例使用独立的初始化上下文，避免重复生成宿主权限资源")
@MockitoBean(types = NotificationTemplate.class)
@SpringBootTest(classes = WorkflowApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:procurement-example;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.liquibase.enabled=false",
                "alt.workflow.examples.enabled=true",
                "alt.workflow.reminders.enabled=false",
                "spring.data.redis.host=127.0.0.1",
                "alt.tenant.remote.enabled=false",
                "alt.camunda.identity.admin.enabled=false",
                "security.data-permission.client.publish-definitions=false",
                "operaton.bpm.database.schema-update=true",
                "operaton.bpm.job-execution.enabled=false",
                "operaton.bpm.history-level=full"
        })
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class ProcurementExampleTest {
    private final ProcessEngine engine;
    private final ApprovalService approvals;
    private final WorkflowStarterService starter;
    private final TaskFormResolver forms;
    private final WorkflowHistoryService history;

    ProcurementExampleTest(
            ProcessEngine engine,
            ApprovalService approvals,
            WorkflowStarterService starter,
            TaskFormResolver forms,
            WorkflowHistoryService history
    ) {
        this.engine = engine;
        this.approvals = approvals;
        this.starter = starter;
        this.forms = forms;
        this.history = history;
    }

    @DynamicPropertySource
    static void isolatedServices(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.port", () -> System.getenv("SECURITY_TEST_REDIS_PORT"));
        registry.add("security.jwt-auth.base64-secret", () -> "A".repeat(256));
        registry.add("security.jwt-auth.base64-secret-refresh", () -> "B".repeat(512));
    }

    @AfterEach
    void clear() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void keepsExistingDeploymentAndSeparatesTheAdminApplicantFromReviewers(
            @Autowired ProcurementExampleHandler examples
    ) {
        final var definitions = engine.getRepositoryService().createProcessDefinitionQuery()
                .processDefinitionKey("demo_equipment_purchase");
        final String deployment = definitions.singleResult().getDeploymentId();
        examples.run(new DefaultApplicationArguments());
        assertThat(definitions.singleResult().getDeploymentId()).isEqualTo(deployment);
        final String id = start("admin", 12000);
        approve(id, "bob", "budget", Map.of("budgetCode", "IT-2027"));
        approve(id, "alice", "technical", Map.of("specNotes", "满足要求"));
        approve(id, "admin", "acceptance", Map.of("inspectionResult", "accepted"));
        approve(id, "bob", "archive", Map.of("assetCode", "IT-011"));
        assertEnded(id);
    }

    @Test
    void joinsBothReviewsAndSkipsSourcingBelowThreshold() {
        final String id = start("bob", 19999);
        assertThat(engine.getTaskService().createTaskQuery().processInstanceId(id).count()).isEqualTo(2);
        approve(id, "alice", "technical", Map.of("specNotes", "规格相符"));
        approve(id, "admin", "budget", Map.of("budgetCode", "IT-2027"));
        approve(id, "bob", "acceptance", Map.of("inspectionResult", "accepted"));
        approve(id, "admin", "archive", Map.of("assetCode", "IT-009"));
        assertEnded(id);
    }

    @Test
    void reroutesReviewsForDifferentApplicantAndRechecksReplacementsAtThreshold() {
        final String id = start("alice", 20000);
        approve(id, "admin", "budget", Map.of("budgetCode", "IT-2027"));
        approve(id, "bob", "technical", Map.of("specNotes", "确认规格"));
        approve(id, "bob", "sourcing", Map.of("supplier", "示例供应商"));
        approve(id, "admin", "authorize", Map.of("orderNumber", "PO-2027-01"));
        approve(id, "alice", "acceptance", Map.of("inspectionResult", "replace"));
        approve(id, "bob", "replacement", Map.of("replacementNote", "已更换"));
        approve(id, "alice", "acceptance", Map.of("inspectionResult", "accepted"));
        approve(id, "admin", "archive", Map.of("assetCode", "IT-010"));
        assertEnded(id);
    }

    private String start(String applicant, int amount) {
        login(applicant);
        final var cmd = new StartByProcessDefinitionCmd();
        cmd.setProcessDefinitionKey("demo_equipment_purchase");
        cmd.setVariables(Map.of(
                "businessCode", "demo_procurement",
                "formConfigVersion", 1,
                "processForm", Map.of("amount", amount, "title", "研发工作站")
        ));
        final String id = starter.startByProcessDefinition(cmd).getInstanceId();
        final var detail = history.getHistoricInstance(id);
        assertThat(detail.getConfigForm().getFields()).extracting("fieldKey").contains("amount", "items");
        assertThat(detail.getGlobalForm().getDefinition().path("root").path("children").size()).isPositive();
        return id;
    }

    private void approve(String id, String actor, String key, Map<String, Object> values) {
        login(actor);
        final var task = engine.getTaskService().createTaskQuery().processInstanceId(id)
                .taskAssignee(actor).taskDefinitionKey(key).singleResult();
        assertThat(task).as("%s 的 %s 待办", actor, key).isNotNull();
        assertThat(forms.resolveByTaskId(task.getId())).singleElement().satisfies(form -> {
            assertThat(form.getFormRef()).isEqualTo("demo_purchase_" + key);
            assertThat(form.getDefinition().path("root").path("children").get(0).path("name").asString())
                    .isEqualTo(values.keySet().iterator().next());
        });
        approvals.execute(task.getId(), new ApprovalCmd("approve", "通过", null, null, values));
    }

    private void assertEnded(String id) {
        assertThat(engine.getHistoryService().createHistoricProcessInstanceQuery()
                .processInstanceId(id).finished().count()).isEqualTo(1);
    }

    private void login(String name) {
        TenantContextHolder.switchTenant("master");
        final var user = SecurityUser.withUsername(name).id(Integer.toString(name.hashCode())).tenant("master")
                .roles(Set.of()).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, Set.of()));
    }
}
