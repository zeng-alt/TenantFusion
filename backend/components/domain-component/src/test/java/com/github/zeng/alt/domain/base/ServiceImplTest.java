package com.github.zeng.alt.domain.base;

import com.github.zeng.alt.api.base.BaseSortReq;
import com.github.zeng.alt.api.base.BaseTreeSortReq;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ServiceImpl 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceImplTest {
    @Test
    void treeSortUsesSiblingOrderAndMovesNodes() {
        final var configuration = new Configuration().addAnnotatedClass(Node.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:sorting")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
        try (var factory = configuration.buildSessionFactory()) {
            factory.inTransaction(session -> {
                session.persist(new Node(1L));
                session.persist(new Node(2L));
                session.persist(new Node(3L));
                session.flush();
                session.clear();
                final var service = new NodeService();
                service.em = session;
                service.sortTree(List.of(new BaseTreeSortReq().setId(1L).setChildren(List.of(
                        new BaseTreeSortReq().setId(3L), new BaseTreeSortReq().setId(2L)
                ))));
                session.clear();
                assertThat(session.find(Node.class, 2L).parent.id).isEqualTo(1L);
                assertThat(session.find(Node.class, 3L).sort).isEqualTo(1);
                assertThat(session.find(Node.class, 2L).sort).isEqualTo(2);
                service.swapSort(List.of(new BaseSortReq().setId(2L).setSort(4)));
                session.clear();
                assertThat(session.find(Node.class, 2L).sort).isEqualTo(4);
            });
        }
    }

    private interface NodeRepository extends BaseRepository<Node, Long> {
    }

    private static class NodeService extends ServiceImpl<NodeRepository, Node> {
    }

    @Entity(name = "SortNode")
    static class Node extends BaseEntity<Long> {
        @Id
        private Long id;
        private Integer sort;
        @ManyToOne
        private Node parent;

        Node() {
        }

        Node(Long id) {
            this.id = id;
        }

        @Override
        public Long getId() {
            return id;
        }
    }
}
