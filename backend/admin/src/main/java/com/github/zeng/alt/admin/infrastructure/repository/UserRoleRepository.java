package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import com.github.zeng.alt.domain.base.BaseRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface UserRoleRepository extends BaseRepository<UserRole, Long> {

    List<UserRole> findByUserId(Long userId);

    List<UserRole> findByRoleId(Long roleId);

    void deleteByUserIdAndRoleId(Long userId, Long roleId);

    void deleteByUserIdAndRoleIdIn(Long userId, Set<Long> roleIds);

    @Query("select membership.role.roleId from UserRole membership where membership.user.userId = :userId")
    Set<Long> listRoleIds(Long userId);

    boolean existsByUserIdAndRoleId(Long userId, Long roleId);
}



