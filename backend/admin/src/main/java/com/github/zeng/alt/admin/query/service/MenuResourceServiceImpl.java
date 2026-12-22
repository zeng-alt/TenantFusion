package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.HttpResource;
import com.github.zeng.alt.admin.infrastructure.entity.MenuResource;
import com.github.zeng.alt.admin.infrastructure.entity.Permission;
import com.github.zeng.alt.admin.infrastructure.entity.QMenuResource;
import com.github.zeng.alt.admin.infrastructure.repository.MenuResourceRepository;
import com.github.zeng.alt.admin.infrastructure.repository.PermissionRepository;
import com.github.zeng.alt.admin.query.api.MenuResourceService;
import com.github.zeng.alt.admin.query.api.dto.MenuResourceDto;
import com.github.zeng.alt.admin.query.service.transformation.MenuResourceDtoTransformation;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * @author zengJiaJun
 * @version 1.0
 * @since 2025年04月09日 16:43
 */
@Service
@RequiredArgsConstructor
public class MenuResourceServiceImpl implements MenuResourceService {

    private final MenuResourceRepository menuResourceDao;
    private final PermissionRepository permissionDao;
    private final MenuResourceDtoTransformation transformation;
    private final SecurityProperties securityProperties;

    private static final Comparator<MenuResourceDto> ORDER =
            Comparator.comparing(MenuResourceDto::getOrder, Comparator.nullsLast(Integer::compareTo));

    @Override
    @Transactional(readOnly = true)
    public List<MenuResourceDto> tree(String id, String roleCode) {
        final var admin = securityProperties.getAdmin();
        if (admin.getId().equals(id) || admin.getCode().equalsIgnoreCase(roleCode)) {
            return treeAll();
        }
        return StringUtils.hasText(roleCode) ? buildTree(permissionDao.findPermissionsByRoleCode(roleCode)) : List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuResourceDto> treeMenu() {
        return buildTree(menuResourceDao.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuResourceDto> treeAll() {
        return buildTree(permissionDao.findAllPermissions());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuResourceDto> treeEnableAll() {
        return buildTree(permissionDao.findAllEnablePermissions());
    }

    // 仅连接本次查询返回的节点，避免沿 JPA children 加载未授权菜单。
    private List<MenuResourceDto> buildTree(List<? extends Permission> permissions) {
        final var menus = new LinkedHashMap<Long, MenuResourceDto>();
        final var buttons = new ArrayList<HttpResource>();
        for (final Permission permission : permissions) {
            if (permission instanceof MenuResource menu) {
                final var node = transformation.menuNode(menu);
                node.setChildren(new ArrayList<>());
                menus.put(node.getId(), node);
            } else if (permission instanceof HttpResource http) {
                buttons.add(http);
            }
        }
        final var roots = new ArrayList<MenuResourceDto>();
        for (final var node : menus.values()) {
            if (node.getParentId() == null) {
                roots.add(node);
            } else if (menus.containsKey(node.getParentId())) {
                menus.get(node.getParentId()).getChildren().add(node);
            }
        }
        for (final var button : buttons) {
            final var parent = menus.get(button.getMenuId());
            if (parent != null) {
                parent.getChildren().add(transformation.buttonNode(button));
            }
        }
        roots.sort(ORDER);
        menus.values().forEach(node -> node.getChildren().sort(ORDER));
        return roots;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuResourceDto> button(Long id) {
        final var children = menuResourceDao.findAll(QMenuResource.menuResource.parent.permissionId.eq(id));
        final var result = new ArrayList<MenuResourceDto>();
        children.forEach(child -> result.add(transformation.to(child)));
        return result;
    }

    @Override
    public Boolean validateMenuPath(String path) {
        return menuResourceDao.existsByPath(path);
    }
}
