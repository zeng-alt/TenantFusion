package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.HttpResource;
import com.github.zeng.alt.admin.infrastructure.entity.MenuResource;
import com.github.zeng.alt.admin.infrastructure.repository.MenuResourceRepository;
import com.github.zeng.alt.admin.infrastructure.repository.PermissionRepository;
import com.github.zeng.alt.admin.query.service.transformation.MenuResourceDtoTransformationImpl;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 菜单树映射和排序。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class MenuResourceServiceImplTest {

    @Test
    void assemblesAndSortsOnlySuppliedNodes() {
        final var menus = mock(MenuResourceRepository.class);
        final var permissions = mock(PermissionRepository.class);
        final var service = new MenuResourceServiceImpl(menus, permissions, new MenuResourceDtoTransformationImpl(), mock());
        final var root = new MenuResource();
        root.setPermissionId(100L);
        root.setRedirect("/first");
        root.setResourceType("MENU");
        final var child = new MenuResource();
        child.setPermissionId(300L);
        child.setParent(root);
        child.setOrder(1);
        final var button = new HttpResource();
        button.setPermissionId(200L);
        button.setMenuId(100L);
        when(permissions.findAllPermissions()).thenReturn(List.of(button, child, root));
        when(menus.findAll()).thenReturn(List.of(child, root));
        final var menu = service.treeAll().getFirst();
        assertThat(menu.getRedirect()).isEqualTo("/first");
        assertThat(menu.getType()).isEqualTo("MENU");
        assertThat(menu.getChildren()).extracting("id").containsExactly(300L, 200L);
        assertThat(menu.getChildren()).extracting("parentId").containsOnly(100L);
        assertThat(menu.getChildren().getLast().getType()).isEqualTo("BUTTON");
        assertThat(service.treeMenu().getFirst().getChildren()).extracting("id").containsExactly(300L);
    }
}
