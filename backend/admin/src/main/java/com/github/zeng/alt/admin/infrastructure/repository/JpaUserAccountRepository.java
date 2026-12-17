package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.domain.port.repository.UserAccountRepository;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 用当前租户的 JPA 存储读取并保存用户写模型。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaUserAccountRepository implements UserAccountRepository {
    private final UserRepository users;
    private final EntityManager entities;
    private final UserAccountMapper mapper;

    @Override
    public Option<UserAccount> findById(Long id) {
        return users.findById(id).map(mapper::toAccount);
    }

    @Override
    public UserAccount save(UserAccount account) {
        final var entity = account.id().map(id -> entities.getReference(User.class, id)).getOrElse(User::new);
        mapper.merge(account, entity);
        return mapper.toAccount(users.save(entity));
    }
}
