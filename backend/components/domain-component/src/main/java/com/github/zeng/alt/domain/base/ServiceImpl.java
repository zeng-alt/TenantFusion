package com.github.zeng.alt.domain.base;

import com.github.zeng.alt.api.base.BaseSortReq;
import com.github.zeng.alt.api.base.BaseTreeSortReq;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.bean.BeanHelper;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ClassUtils;
import org.springframework.util.CollectionUtils;

import java.util.List;

/**
 * @author zengJiaJun
 * @crateTime 2025年12月15日 13:52
 * @version 1.0
 */
public abstract class ServiceImpl<M extends BaseRepository<T, Long>, T extends BaseEntity<Long>> implements IService<T> {

    protected Log log = LogFactory.getLog(getClass());

    @Autowired
    protected M repository;

    @Autowired
    @PersistenceContext
    protected EntityManager em;

    @Override
    public M getRepository() {
        return repository;
    }

    protected Class<T> entityClass = currentModelClass();

    @Override
    public Class<T> getEntityClass() {
        return entityClass;
    }

    protected Class<T> mapperClass = currentMapperClass();

    protected Class<T> currentMapperClass() {
        return (Class<T>) this.getResolvableType().as(ServiceImpl.class).getGeneric(0).getType();
    }

    protected Class<T> currentModelClass() {
        return (Class<T>) this.getResolvableType().as(ServiceImpl.class).getGeneric(1).getType();
    }

    /**
     * @see ResolvableType
     * @since 3.4.3
     */
    protected ResolvableType getResolvableType() {
        return ResolvableType.forClass(ClassUtils.getUserClass(getClass()));
    }

    @Override
    public Option<T> getById(Long id) {
        return repository.findById(id);
    }

    @Override
    public Long save(T entity) {
        return repository.save(entity).getId();
    }

    @Override
    public List<T> list() {
        return repository.findAll();
    }

    @Override
    public Iterable<T> list(T t) {
        ExampleMatcher matcher = ExampleMatcher.matchingAll()
                .withIgnoreNullValues()
                .withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING);
        Example<T> example = Example.of(t, matcher);
        return repository.findAll(example);
    }

    @Override
    public Long update(T entity) {
        return repository
                .findById(entity.getId())
                .map(e -> {
                    org.springframework.beans.BeanUtils.copyProperties(entity, e);
                    return repository.save(e);
                })
                .map(T::getId)
                .getOrNull();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public T updateAll(T entity) {
        return repository.save(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        if (id == null) return;
        this.deleteByIds(List.of(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        repository.deleteAllById(ids);
    }


    @Override
    public <P extends BasePage> PageRestResponse<T> listForPage(P page) {
        return listForPage(page, BeanHelper.copyToObject(page, entityClass));
    }

    @Override
    public <P extends BasePage> PageRestResponse<T> listForPage(P page, T entity) {
        ExampleMatcher matcher = ExampleMatcher.matchingAll()
                .withIgnoreNullValues()
                .withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING);
        Example<T> example = Example.of(entity, matcher);
        return PageRestResponse.of(repository.findAll(example, page.toPage()));
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(List<BaseSortReq> req) {
        if (CollectionUtils.isEmpty(req)) {
            return;
        }
        final String entityName = em.getMetamodel().entity(entityClass).getName();
        final var update = em.createQuery("""
                update %s e set e.sort = :sort where id(e) = :id
                """.formatted(entityName));
        req.forEach(item -> update.setParameter("sort", item.getSort())
                .setParameter("id", item.getId()).executeUpdate());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void swapSort(List<BaseSortReq> req) {
        sort(req);
    }

    /** 与树形排序请求一致，按同级列表位置从 1 排序，根节点不设父级。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sortTree(List<BaseTreeSortReq> req) {
        if (CollectionUtils.isEmpty(req)) {
            return;
        }
        final String entityName = em.getMetamodel().entity(entityClass).getName();
        final var update = em.createQuery("""
                update %s e set e.sort = :sort, e.parent = :parent where id(e) = :id
                """.formatted(entityName));
        updateChildren(req, null, update);
    }

    private void updateChildren(List<BaseTreeSortReq> nodes, T parent, Query update) {
        int position = 1;
        for (BaseTreeSortReq node : nodes) {
            update.setParameter("sort", position++)
                    .setParameter("parent", parent)
                    .setParameter("id", node.getId())
                    .executeUpdate();
            if (!CollectionUtils.isEmpty(node.getChildren())) {
                updateChildren(node.getChildren(), em.getReference(entityClass, node.getId()), update);
            }
        }
    }
}
