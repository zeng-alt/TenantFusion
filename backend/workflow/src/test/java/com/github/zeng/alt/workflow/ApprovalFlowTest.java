package com.github.zeng.alt.workflow;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.workflow.model.ApprovalCmd;
import com.github.zeng.alt.workflow.model.StartByProcessDefinitionCmd;
import com.github.zeng.alt.workflow.model.WorkbenchQuery;
import com.github.zeng.alt.workflow.service.WorkflowStarterService;
import com.github.zeng.alt.workflow.service.impl.ApprovalService;
import com.github.zeng.alt.workflow.controller.WorkflowWorkspaceController;
import com.github.zeng.alt.workflow.service.impl.TaskReminderService;
import com.github.zeng.alt.workflow.model.AssignmentCmd;
import com.github.zeng.alt.workflow.model.StartDraftCmd;
import com.github.zeng.alt.notification.NotificationTemplate;
import java.time.LocalDateTime;
import com.github.zeng.alt.workflow.service.impl.WorkbenchQueryService;
import com.github.zeng.alt.workflow.service.impl.WorkflowDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.operaton.bpm.engine.ProcessEngine;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.aot.DisabledInAotMode;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

/**
 * 真实 H2、Operaton 和工作流宿主，外部 Admin 选人目录由测试提供。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Tag("docker")
@EnabledIfEnvironmentVariable(named = "SECURITY_DOCKER_TESTS", matches = "true")
@ActiveProfiles("upgrade-test")
@DisabledInAotMode("使用 Mockito 替代宿主外的组织目录")
@MockitoBean(types = {WorkflowDirectory.class, NotificationTemplate.class})
@SpringBootTest(classes = WorkflowApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:approval-flow;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.liquibase.enabled=false",
                "spring.data.redis.host=127.0.0.1",
                "alt.tenant.remote.enabled=false",
                "alt.camunda.identity.admin.enabled=false",
                "security.data-permission.client.publish-definitions=false",
                "operaton.bpm.database.schema-update=true",
                "operaton.bpm.job-execution.enabled=false",
                "operaton.bpm.history-level=full"
        })
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class ApprovalFlowTest {
    private final ProcessEngine engine;
    private final ApprovalService approvals;
    private final WorkflowStarterService starter;
    private final WorkbenchQueryService workbench;
    private final WorkflowDirectory directory;
    private final WorkflowWorkspaceController workspace;
    private final TaskReminderService reminders;
    private final NotificationTemplate notifications;
    private String deployment;

    ApprovalFlowTest(ProcessEngine engine, ApprovalService approvals, WorkflowStarterService starter,
                     WorkbenchQueryService workbench, WorkflowDirectory directory,
                     WorkflowWorkspaceController workspace, TaskReminderService reminders,
                     NotificationTemplate notifications) {
        this.engine = engine;
        this.approvals = approvals;
        this.starter = starter;
        this.workbench = workbench;
        this.directory = directory;
        this.workspace = workspace;
        this.reminders = reminders;
        this.notifications = notifications;
    }

    @DynamicPropertySource
    static void isolatedServices(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.port", () -> System.getenv("SECURITY_TEST_REDIS_PORT"));
        registry.add("security.jwt-auth.base64-secret", () -> "A".repeat(256));
        registry.add("security.jwt-auth.base64-secret-refresh", () -> "B".repeat(512));
    }

    @BeforeEach
    void deploy() {
        login("alice");
        when(directory.require(eq("users"), anyString())).thenAnswer(call -> call.getArgument(1));
        deployment = engine.getRepositoryService().createDeployment().tenantId("master")
                .addString("leave.bpmn", """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" targetNamespace="office">
                          <process id="leave" name="请假" isExecutable="true" camunda:historyTimeToLive="1">
                            <startEvent id="start"/>
                            <sequenceFlow id="f1" sourceRef="start" targetRef="edit"/>
                            <userTask id="edit" name="填写" camunda:assignee="${initiator}"/>
                            <sequenceFlow id="f2" sourceRef="edit" targetRef="review"/>
                            <userTask id="review" name="审核" camunda:assignee="bob"/>
                            <sequenceFlow id="f3" sourceRef="review" targetRef="end"/>
                            <endEvent id="end"/>
                          </process>
                        </definitions>
                        """).deploy().getId();
    }

    @AfterEach
    void clean() {
        try {
            if (deployment != null) {
                engine.getRepositoryService().deleteDeployment(deployment, true);
            }
        } finally {
            UserContextHolder.clear();
            TenantContextHolder.clear();
        }
    }

    @Test
    void returnsResubmitsCopiesAndCompletesAfterAdditionalSignature() {
        final String pid = start();
        act(pid, "approve", null);
        assertThatThrownBy(() -> act(pid, "approve", null)).isInstanceOf(BaseException.class);
        login("bob");
        assertThatThrownBy(() -> approvals.execute(task(pid), new ApprovalCmd("return", "修改", null, "other", null)))
                .isInstanceOf(BaseException.class);
        approvals.execute(task(pid), new ApprovalCmd("return", "补充材料", null, "edit", null));
        login("alice");
        act(pid, "approve", null);
        login("bob");
        act(pid, "copy", "carol");
        act(pid, "addSign", "dave");
        assertThat(workbench.done(new WorkbenchQuery()).getData().getPageData())
                .filteredOn(row -> pid.equals(row.processInstanceId())).extracting("action").contains("addSign");
        act(pid, "removeSign", null);
        act(pid, "addSign", "dave");
        login("dave");
        act(pid, "signed", null);
        login("bob");
        act(pid, "approve", null);
        assertThat(engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(pid).count()).isZero();
        assertThat(workbench.done(new WorkbenchQuery()).getData().getPageData())
                .filteredOn(row -> pid.equals(row.processInstanceId())).extracting("action")
                .containsExactlyInAnyOrder("approve", "addSign", "removeSign", "addSign", "return");
        login("carol");
        assertThat(workbench.copied(new WorkbenchQuery()).getData().getPageData())
                .extracting("processInstanceId").contains(pid);
        verify(notifications).send(argThat(notice -> "carol".equals(notice.recipient())
                && "copy".equals(notice.category()) && pid.equals(notice.referenceId())
                && ("/my-flow/detail/" + pid).equals(notice.targetPath())
                && notice.persistent() && notice.dedupKey() == null));
        assertThat(workbench.timeline(pid)).extracting("action").containsSubsequence("copy", "addSign", "signed");
        login("outsider");
        assertThatThrownBy(() -> workbench.timeline(pid)).isInstanceOf(BaseException.class);
    }

    @Test
    void delegatesThenTransfersRejectsAndWithdraws() {
        final String pid = start();
        act(pid, "delegate", "bob");
        login("bob");
        act(pid, "resolve", null);
        login("alice");
        act(pid, "transfer", "dave");
        approvals.remind(pid);
        login("dave");
        act(pid, "reject", null);
        assertThat(workbench.timeline(pid)).extracting("action").containsExactly(
                "delegate", "resolve", "transfer", "remind", "reject");
        login("alice");
        final String second = start();
        login("bob");
        assertThatThrownBy(() -> approvals.withdraw(second, "")).isInstanceOf(BaseException.class);
        login("alice");
        approvals.withdraw(second, "取消");
        assertThat(workbench.timeline(second)).extracting("action").containsExactly("withdraw");
    }

    @Test
    void scopesDraftsToCreatorAndRestoresUnfinishedProxyTasks() {
        final var draft = workspace.saveDraft(new StartDraftCmd(null, "我的请假", "{\"days\":2}")).getData();
        assertThat(workspace.catalog().getData().get("processes")).extracting("value").contains("leave");
        login("bob");
        assertThat(workspace.drafts().getData()).isEmpty();
        assertThatThrownBy(() -> workspace.saveDraft(new StartDraftCmd(draft, "test", "{}")))
                .isInstanceOf(BaseException.class);
        login("alice");
        workspace.deleteDraft(draft);
        assertThat(workspace.drafts().getData()).isEmpty();
        final String id = start();
        final var now = LocalDateTime.now();
        workspace.save(new AssignmentCmd("proxy", "bob", "eve", now.minusMinutes(1), now.plusMinutes(10)));
        reminders.inspect(1);
        assertThat(assignee(id)).isEqualTo("eve");
        workspace.save(new AssignmentCmd("proxy", null, null, null, null));
        reminders.inspect(1);
        assertThat(assignee(id)).isEqualTo("alice");
        assertThat(workbench.timeline(id)).extracting("action").containsExactly("proxy", "restore");
    }

    @Test
    void returnsSignaturesToTheNewHandlerAfterTransfer() {
        final String pid = start();
        act(pid, "delegate", "bob");
        login("bob");
        act(pid, "resolve", null);
        login("alice");
        act(pid, "transfer", "dave");
        login("dave");
        act(pid, "addSign", "carol");
        login("carol");
        act(pid, "signed", null);
        assertThat(assignee(pid)).isEqualTo("dave");
        login("dave");
        act(pid, "addSign", "carol");
        act(pid, "removeSign", null);
        assertThat(assignee(pid)).isEqualTo("dave");
    }

    @Test
    void requestsDeduplicationForRepeatedOverdueScans() {
        final String pid = start();
        engine.getTaskService().setDueDate(task(pid), new java.util.Date(1000L));
        final String taskId = task(pid);
        reminders.inspect(1);
        reminders.inspect(1);
        verify(notifications, times(2)).send(argThat(notice -> "overdue".equals(notice.category())
                && "alice".equals(notice.recipient()) && "master".equals(notice.tenant())
                && taskId.equals(notice.dedupKey()) && notice.persistent()));
    }

    @Test
    void claimsOnlyForActualCandidatesAndReleasesToThePool() {
        final String pid = start();
        final String taskId = task(pid);
        final var service = engine.getTaskService();
        service.setAssignee(taskId, null);
        service.addCandidateGroup(taskId, "reviewers");
        assertThatThrownBy(() -> act(pid, "claim", null)).isInstanceOf(BaseException.class);
        final var account = SecurityUser.withUsername("amy").id("102").tenant("master")
                .roles(new org.springframework.security.core.authority.SimpleGrantedAuthority("reviewers")).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                account, null, account.getAuthorities()));
        act(pid, "claim", null);
        assertThat(assignee(pid)).isEqualTo("amy");
        act(pid, "unclaim", null);
        assertThat(assignee(pid)).isNull();
    }

    @Test
    void honorsSelectedVersionAndRejectsMismatchedKeys() {
        final var repository = engine.getRepositoryService();
        final var first = repository.createProcessDefinitionQuery().deploymentId(deployment).singleResult();
        final var next = repository.createDeployment().tenantId("master").addString("next.bpmn", """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                  xmlns:camunda="http://camunda.org/schema/1.0/bpmn" targetNamespace="office">
                  <process id="leave" isExecutable="true" camunda:historyTimeToLive="1">
                    <startEvent id="begin"/>
                    <sequenceFlow id="path" sourceRef="begin" targetRef="stop"/>
                    <endEvent id="stop"/>
                  </process>
                </definitions>
                """).deploy();
        try {
            final var cmd = new StartByProcessDefinitionCmd();
            cmd.setProcessDefinitionKey("other");
            cmd.setProcessDefinitionId(first.getId());
            assertThatThrownBy(() -> starter.startByProcessDefinition(cmd)).isInstanceOf(BaseException.class);
            cmd.setProcessDefinitionKey("leave");
            final var instance = starter.startByProcessDefinition(cmd);
            assertThat(assignee(instance.getInstanceId())).isEqualTo("alice");
        } finally {
            repository.deleteDeployment(next.getId(), true);
        }
    }

    private String assignee(String pid) {
        return engine.getTaskService().createTaskQuery().processInstanceId(pid).singleResult().getAssignee();
    }

    private String start() {
        final var cmd = new StartByProcessDefinitionCmd();
        cmd.setProcessDefinitionKey("leave");
        cmd.setBusinessKey("leave-test");
        return starter.startByProcessDefinition(cmd).getInstanceId();
    }

    private void act(String pid, String action, String target) {
        approvals.execute(task(pid), new ApprovalCmd(action, "意见", target, null, Map.of()));
    }

    private String task(String pid) {
        return engine.getTaskService().createTaskQuery().processInstanceId(pid).singleResult().getId();
    }

    private void login(String name) {
        TenantContextHolder.switchTenant("master");
        final var user = SecurityUser.withUsername(name).id(Integer.toString(name.hashCode())).tenant("master")
                .roles(Set.of()).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, Set.of()));
    }
}
