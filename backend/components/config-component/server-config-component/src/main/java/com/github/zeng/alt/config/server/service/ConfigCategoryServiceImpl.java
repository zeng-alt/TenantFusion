package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import io.vavr.control.Either;
import io.vavr.control.Option;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * 分类父子关系、参数关联及删除规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigCategoryServiceImpl implements ConfigCategoryService {
    private final ConfigStorageTemplate storage;
    private final ConfigPublishService publish;
    private final ConfigOperatorResolver operator;

    @Override
    public Either<String, List<ConfigCategoryDto>> list(String appCode) {
        return storage.getApp(appCode).toEither("内部配置空间不存在")
                .map(app -> storage.listCategories(app.appId()));
    }

    @Override
    public Either<String, ConfigCategoryDto> create(ConfigCategoryCmd command) {
        return storage.execute(() -> storage.getApp(command.appCode()).toEither("内部配置空间不存在")
                .flatMap(app -> save(ConfigCategoryDto.builder().appId(app.appId())
                        .group("category-" + UUID.randomUUID()).createdBy(operator.getOperator()).build(), command)));
    }

    @Override
    public Either<String, ConfigCategoryDto> update(Long categoryId, ConfigCategoryCmd command) {
        return storage.execute(() -> storage.getCategory(categoryId).toEither("分类不存在")
                .flatMap(category -> storage.getApp(category.appId()).toEither("内部配置空间不存在")
                        .filterOrElse(app -> app.appCode().equals(command.appCode()), ignored -> "分类不属于当前配置空间")
                        .flatMap(ignored -> save(category, command))));
    }

    private Either<String, ConfigCategoryDto> save(ConfigCategoryDto category, ConfigCategoryCmd command) {
        final List<ConfigCategoryDto> categories = storage.listCategories(category.appId());
        if (command.parentId() != null && categories.stream()
                .noneMatch(item -> item.categoryId().equals(command.parentId()))) {
            return Either.left("父分类不存在");
        }
        if (category.categoryId() != null && command.parentId() != null
                && descendants(categories, category.categoryId()).contains(command.parentId())) {
            return Either.left("不能将分类移动到自身或子分类下");
        }
        if (categories.stream().anyMatch(item -> !Objects.equals(item.categoryId(), category.categoryId())
                && Objects.equals(item.parentId(), command.parentId()) && item.name().equals(command.name().trim()))) {
            return Either.left("同一父分类下已存在同名分类");
        }
        return Either.right(storage.saveCategory(category.toBuilder().parentId(command.parentId())
                .name(command.name().trim()).sortOrder(Option.of(command.sortOrder()).getOrElse(0))
                .lastModifiedBy(operator.getOperator()).build()));
    }

    @Override
    public Either<String, Long> delete(Long categoryId) {
        return storage.execute(() -> storage.getCategory(categoryId).toEither("分类不存在").flatMap(category -> {
            if (storage.listCategories(category.appId()).stream().anyMatch(item -> categoryId.equals(item.parentId()))) {
                return Either.left("请先删除或移动子分类");
            }
            return storage.getApp(category.appId()).toEither("内部配置空间不存在")
                    .flatMap(app -> publish.getPublishedConfigs(app.appCode())).flatMap(items -> {
                        final var configs = storage.listConfigs(category.appId()).stream()
                                .filter(config -> Objects.equals(config.categoryId(), categoryId)).toList();
                        final var ids = configs.stream().map(config -> config.configId()).collect(Collectors.toSet());
                        final boolean hasPublished = items.stream().anyMatch(item -> ids.contains(item.getConfigId()));
                        final boolean hasDraft = configs.stream().anyMatch(config -> !"deleted".equals(config.status()));
                        if (hasPublished || hasDraft) {
                            return Either.left("分类仍有参数，请先删除参数或保留该分类");
                        }
                        storage.deleteCategory(categoryId);
                        return Either.right(categoryId);
                    });
        }));
    }

    @Override
    public Either<String, Set<Long>> listIds(String appCode, Long categoryId) {
        if (categoryId == null) {
            return Either.right(Set.of());
        }
        return list(appCode).flatMap(categories -> Option.ofOptional(categories.stream()
                .filter(item -> categoryId.equals(item.categoryId())).findFirst()).toEither("分类不存在")
                .map(ignored -> {
                    final Set<Long> ids = descendants(categories, categoryId);
                    return categories.stream().filter(item -> ids.contains(item.categoryId()))
                            .map(ConfigCategoryDto::categoryId).collect(Collectors.toUnmodifiableSet());
                }));
    }

    private Set<Long> descendants(List<ConfigCategoryDto> categories, Long categoryId) {
        return Stream.concat(Stream.of(categoryId), categories.stream()
                .filter(item -> Objects.equals(item.parentId(), categoryId))
                .flatMap(item -> descendants(categories, item.categoryId()).stream()))
                .collect(Collectors.toUnmodifiableSet());
    }
}
