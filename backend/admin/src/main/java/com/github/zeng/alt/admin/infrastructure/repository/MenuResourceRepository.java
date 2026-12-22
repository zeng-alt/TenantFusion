package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.MenuResource;
import com.github.zeng.alt.domain.base.BaseRepository;
import com.github.zeng.alt.rest.annotation.CrudRest;

import java.util.List;

@CrudRest(path = "/v1/menu", sort = true, patchIgnore = "code")
public interface MenuResourceRepository extends BaseRepository<MenuResource, Long> {

    List<MenuResource> findByParentIsNull();

    Boolean existsByPath(String path);

}