package com.github.zeng.alt.admin.query.service.transformation;

import com.github.zeng.alt.admin.infrastructure.entity.HttpResource;
import com.github.zeng.alt.admin.infrastructure.entity.MenuResource;
import com.github.zeng.alt.admin.query.api.dto.MenuResourceDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.springframework.util.CollectionUtils;

import java.util.Comparator;
import java.util.List;

/**
 * @author zengJiaJun
 * @version 1.0
 * @since 2025年04月09日 16:57
 */
@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface MenuResourceDtoTransformation {

    @Mapping(target = "type", source = "resourceType")
    @Mapping(target = "parentId", source = "parent.id")
    @Mapping(target = "children", ignore = true)
    MenuResourceDto menuNode(MenuResource menu);

    @Mapping(target = "type", constant = "BUTTON")
    @Mapping(target = "parentId", source = "menuId")
    @Mapping(target = "show", constant = "false")
    @Mapping(target = "children", expression = "java(java.util.List.of())")
    MenuResourceDto buttonNode(HttpResource resource);

    default MenuResourceDto to(MenuResource menu) {
        final var node = menuNode(menu);
        final var children = menu.getChildren();
        if (!CollectionUtils.isEmpty(children)) {
            node.setChildren(children.stream()
                    .sorted(Comparator.comparingInt(child -> child.getOrder() == null ? 0 : child.getOrder()))
                    .map(this::to)
                    .toList());
        }
        return node;
    }
}
