package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.query.UserDetailDto;
import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.domain.port.query.UserSearchQuery;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserQueryRepository;
import com.github.zeng.alt.admin.interfaces.rest.UserController;
import com.github.zeng.alt.admin.interfaces.rest.UserQueryController;
import com.github.zeng.alt.api.rest.PageEntity;
import com.github.zeng.alt.event.jdbc.EventJdbcAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.aot.generate.ClassNameGenerator;
import org.springframework.aot.generate.DefaultGenerationContext;
import org.springframework.aot.generate.GeneratedFiles;
import org.springframework.aot.generate.InMemoryGeneratedFiles;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.aot.ApplicationContextAotGenerator;
import org.springframework.javapoet.ClassName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证原生用户分页、详情和角色 DTO 的实际序列化可达性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserDataPermissionAotTest {
    @Test
    void shouldRegisterPaginationEntityAndNestedRoleBindings() {
        try (final var context = new AnnotationConfigApplicationContext()) {
            // Admin 的分页包装由事件模块注册，用户 DTO 由 MVC 返回类型推断。
            context.register(
                    EventJdbcAutoConfiguration.class,
                    UserQueryController.class,
                    UserController.class,
                    JpaUserQueryRepository.class
            );
            final var generation = new DefaultGenerationContext(
                    new ClassNameGenerator(ClassName.get(UserDataPermissionAotTest.class)),
                    new InMemoryGeneratedFiles());
            new ApplicationContextAotGenerator().processAheadOfTime(context, generation);
            final var reflection = RuntimeHintsPredicates.reflection();
            assertThat(reflection.onMethod(PageEntity.class, "getTotal").test(generation.getRuntimeHints())).isTrue();
            assertThat(reflection.onMethod(PageEntity.class, "getPageData")
                    .test(generation.getRuntimeHints())).isTrue();
            assertThat(reflection.onMethod(UserDetailDto.class, "userId").test(generation.getRuntimeHints())).isTrue();
            assertThat(reflection.onMethod(UserInfoDto.class, "getUsername").test(generation.getRuntimeHints())).isTrue();
            assertThat(reflection.onMethod(UserSearchQuery.class, "getUsername")
                    .test(generation.getRuntimeHints())).isTrue();
            assertThat(reflection.onMethod(UserDto.UserRoleDto.class, "getRole")
                    .test(generation.getRuntimeHints())).isTrue();
        }
    }

    @Test
    void generatesUserResourceFromRepositoryAndEntityAnnotationsAlone() throws Exception {
        final var beans = new DefaultListableBeanFactory();
        beans.registerBeanDefinition("users", new RootBeanDefinition(JpaUserQueryRepository.class));
        final var files = new InMemoryGeneratedFiles();
        final var generation = new DefaultGenerationContext(
                new ClassNameGenerator(ClassName.get(UserDataPermissionAotTest.class)),
                files
        );
        SecurityOperationCatalogConfiguration.securityOperationCatalogAotProcessor()
                .processAheadOfTime(beans).applyTo(generation, null);
        final String manifest = files.getGeneratedFileContent(
                GeneratedFiles.Kind.RESOURCE,
                SecurityOperationCatalogConfiguration.MANIFEST
        );
        assertThat(manifest).contains("\"resource\":\"user\"", "用户", "#page(", "#findDetail(");
    }
}
