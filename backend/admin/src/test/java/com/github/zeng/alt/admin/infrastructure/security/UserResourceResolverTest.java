package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.admin.domain.port.security.UserResourceResolver;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.security.abac.AbacMethodContext;
import com.github.zeng.alt.security.abac.method.AbacValueResolver;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 用户资源解析器：按声明名读取 ID，非法 ID 与缺失资源 fail-closed。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserResourceResolverTest {
    private final UserRepository users = mock(UserRepository.class);
    private final UserResourceResolver resolver =
            new JpaUserResourceResolver(users, Mappers.getMapper(AbacUserMapper.class));

    private AbacMethodContext context(Object id) throws Exception {
        return new AbacMethodContext(Object.class.getMethod("toString"), UserResourceResolver.class,
                new Object[]{id}, Map.of("id", id), "user:update");
    }

    @Test
    void discoversResourceResolverWithSpringComponentScanning() {
        final var scanner = new ClassPathScanningCandidateComponentProvider(true);
        assertThat(scanner.findCandidateComponents(JpaUserResourceResolver.class.getPackageName()))
                .extracting(BeanDefinition::getBeanClassName)
                .contains(JpaUserResourceResolver.class.getName());
    }

    @Test
    void shouldResolveTrustedAttributesFromDatabase() throws Exception {
        final User user = new User();
        user.setUserId(42L);
        user.setDeptId(20L);
        user.setTenantBy("t001");
        user.setEnabled(true);
        when(users.findById(42L)).thenReturn(Option.of(user));

        final AbacUserDto resource = resolver.resolve(context(42L));
        assertThat(resource).isEqualTo(new AbacUserDto(42L, "t001", Option.of(20L), true));
    }

    @Test
    void shouldProjectUnsetDepartmentAsNull() {
        final AbacUserDto resource = new AbacUserDto(42L, "t001", Option.none(), true);
        final Map<String, Object> attributes = new AbacValueResolver().projectResource(AbacUserDto.class, resource);
        assertThat(attributes).hasSize(4).containsEntry("deptId", null);
    }

    @Test
    void shouldRejectMalformedResourceId() throws Exception {
        assertThatThrownBy(() -> resolver.resolve(context("abc"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectMissingResource() throws Exception {
        when(users.findById(42L)).thenReturn(Option.none());

        assertThatThrownBy(() -> resolver.resolve(context(42L))).isInstanceOf(IllegalStateException.class);
    }
}
