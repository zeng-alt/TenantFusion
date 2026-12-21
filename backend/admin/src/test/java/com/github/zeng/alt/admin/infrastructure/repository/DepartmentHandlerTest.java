package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.Department;
import com.github.zeng.alt.admin.infrastructure.projection.DeptTreeEntityDto;
import com.github.zeng.alt.api.rest.RestResponse;
import com.querydsl.core.types.Predicate;
import io.vavr.control.Option;
import org.hibernate.Hibernate;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.servlet.function.EntityResponse;
import org.springframework.web.servlet.function.ServerRequest;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 通过实际生成的 Handler 与 MapStruct 实现验证部门局部更新及树查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DepartmentHandlerTest {
    private final DepartmentRepository repository = mock(DepartmentRepository.class);
    private final DepartmentHandler handler = new DepartmentHandler(
            repository, new DepartmentMapperImpl(), new DepartmentPatchMapperImpl()
    );
    private final ServerRequest request = mock(ServerRequest.class);

    @Test
    void patchOnlyChangesSubmittedFields() throws Exception {
        final var department = department(1L);
        department.setEnabled(false);
        department.addChild(department(2L));
        when(repository.findById(1L)).thenReturn(Option.of(department));
        when(request.pathVariable("id")).thenReturn("1");
        patch("""
                {"remark":"kept","children":[]}
                """);
        assertThat(department.getEnabled()).isFalse();
        assertThat(department.getChildren()).hasSize(1);
        department.setEnabled(true);
        patch("""
                {"enabled":false}
                """);
        assertThat(department.getEnabled()).isFalse();
        assertThat(department.getRemark()).isEqualTo("kept");
    }

    private void patch(String json) throws Exception {
        final var mapper = JsonMapper.builder().build();
        doAnswer(invocation -> mapper.readValue(json, (Class<?>) invocation.getArgument(0)))
                .when(request).body(any(Class.class));
        handler.patch(request);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void persistsOnlySubmittedFieldsAndKeepsTreeAssociationsIntact(boolean loaded) throws Exception {
        final var configuration = new Configuration().addAnnotatedClass(Department.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:departments")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
        try (var factory = configuration.buildSessionFactory();
             var session = factory.withOptions().tenantIdentifier("demo").openSession()) {
            final var tx = session.beginTransaction();
            final var parent = new Department();
            parent.setDeptName("parent");
            final var child = new Department();
            child.setDeptName("child");
            child.setParent(parent);
            child.setEnabled(false);
            session.persist(parent);
            session.persist(child);
            session.flush();
            session.clear();

            final var root = session.find(Department.class, parent.getId());
            if (loaded) {
                Hibernate.initialize(root.getChildren());
            }
            when(repository.findAll(any(Predicate.class), any(Sort.class)))
                    .thenAnswer(call -> session.createQuery("from Department", Department.class).list());
            final var response = (EntityResponse<?>) handler.tree(request);
            final var body = (RestResponse<?>) response.entity();
            final var dto = (DeptTreeEntityDto) ((List<?>) body.getData()).getFirst();
            assertThat(dto.getChildren()).extracting(DeptTreeEntityDto::getDeptId).containsExactly(child.getId());
            assertThat(Hibernate.isInitialized(root.getChildren())).isEqualTo(loaded);
            assertThat(root.getChildren()).hasSize(1);

            when(repository.findById(child.getId())).thenReturn(Option.of(session.find(Department.class, child.getId())));
            when(request.pathVariable("id")).thenReturn(child.getId().toString());
            patch("""
                    {"remark":"edited"}
                    """);
            session.flush();
            session.clear();
            final var saved = session.find(Department.class, child.getId());
            assertThat(saved.getEnabled()).isFalse();
            assertThat(saved.getRemark()).isEqualTo("edited");
            tx.rollback();
        }
    }

    @Test
    void listUsesOneBasedPageAndConfiguredSort() {
        when(request.param("pageNo")).thenReturn(java.util.Optional.of("2"));
        when(request.param("pageSize")).thenReturn(java.util.Optional.of("5"));
        final var pageable = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findAll(any(Predicate.class), pageable.capture())).thenReturn(Page.empty());
        handler.list(request);
        assertThat(pageable.getValue().getOffset()).isEqualTo(5);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("deptSort"));
    }

    private Department department(long id) {
        final var department = new Department();
        department.setDeptId(id);
        return department;
    }
}
