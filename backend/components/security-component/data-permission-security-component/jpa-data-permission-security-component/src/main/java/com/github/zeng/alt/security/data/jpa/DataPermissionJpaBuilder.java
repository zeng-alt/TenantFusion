package com.github.zeng.alt.security.data.jpa;

import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.vavr.control.Either;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.Querydsl;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

import java.beans.Introspector;
import java.util.List;

/**
 * 单次查询构建器；终结操作重新授权，分页内容和计数共用一次授权快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionJpaBuilder<T> {
    private final EntityManager entityManager;
    private final DataPermissionJpaTemplate permissions;
    private final DataPermissionEntityMapping mapping;
    private final PathBuilder<T> root;
    private final SimpleJpaRepository<T, Object> repository;
    private final Querydsl querydsl;
    private Predicate business = Expressions.TRUE;
    private Specification<T> specification = (r, q, cb) -> cb.conjunction();
    private boolean criteriaMode;
    private boolean querydslMode;

    DataPermissionJpaBuilder(
            EntityManager entityManager,
            Class<T> entity,
            DataPermissionJpaTemplate permissions,
            DataPermissionEntityMapping mapping
    ) {
        this.entityManager = entityManager;
        this.permissions = permissions;
        this.mapping = mapping;
        root = new PathBuilder<>(entity, Introspector.decapitalize(entity.getSimpleName()));
        repository = new SimpleJpaRepository<>(entity, entityManager);
        querydsl = new Querydsl(entityManager, root);
    }

    public DataPermissionJpaBuilder<T> where(Predicate condition) {
        if (criteriaMode) {
            throw new IllegalStateException("Cannot mix Specification and Querydsl in one query");
        }
        querydslMode = true;
        business = new BooleanBuilder(business).and(condition);
        return this;
    }

    public DataPermissionJpaBuilder<T> where(Specification<T> condition) {
        if (querydslMode) {
            throw new IllegalStateException("Cannot mix Specification and Querydsl in one query");
        }
        criteriaMode = true;
        specification = specification.and(condition);
        return this;
    }

    public Either<String, Page<T>> page(Pageable pageable) {
        return permissions.execute(mapping, () -> {
            if (criteriaMode) {
                return repository.findAll(specification, pageable);
            }
            final List<T> content = querydsl.applyPagination(pageable, select()).fetch();
            return new PageImpl<>(content, pageable, countRows());
        });
    }

    public Either<String, List<T>> list(Sort sort) {
        return permissions.execute(mapping, () -> criteriaMode
                ? repository.findAll(specification, sort)
                : querydsl.applySorting(sort, select()).fetch());
    }

    public Either<String, Option<T>> getDetail(Object id) {
        return permissions.execute(mapping, () -> {
            final var entity = entityManager.getMetamodel().entity(root.getType());
            final var idType = entity.getIdType().getJavaType();
            final String property = entity.getId(idType).getName();
            final Object value = DefaultConversionService.getSharedInstance().convert(id, idType);
            if (criteriaMode) {
                final Specification<T> byId = (r, q, cb) -> cb.equal(r.get(property), value);
                return Option.ofOptional(repository.findOne(specification.and(byId)));
            }
            final var byId = Expressions.booleanOperation(Ops.EQ, root.get(property, idType), Expressions.constant(value));
            return Option.of(select().where(byId).fetchFirst());
        });
    }

    public Either<String, Long> count() {
        return permissions.execute(mapping, this::countRows);
    }

    public Either<String, Boolean> exists() {
        return permissions.execute(mapping, () -> criteriaMode
                ? repository.exists(specification)
                : select().select(Expressions.ONE).fetchFirst() != null);
    }

    private JPAQuery<T> select() {
        return new JPAQueryFactory(entityManager).selectFrom(root).where(business);
    }

    private long countRows() {
        if (criteriaMode) {
            return repository.count(specification);
        }
        return Option.of(select().select(root.count()).fetchOne()).getOrElse(0L);
    }
}
