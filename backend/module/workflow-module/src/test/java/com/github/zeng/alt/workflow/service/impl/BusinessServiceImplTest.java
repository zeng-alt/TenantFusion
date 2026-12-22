package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.workflow.entity.BusinessEntity;
import com.github.zeng.alt.workflow.mapper.BusinessMapper;
import com.github.zeng.alt.workflow.model.BusinessUpdateCmd;
import com.github.zeng.alt.workflow.model.BusinessVO;
import com.github.zeng.alt.workflow.repository.BusinessRepository;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 业务节点移动与删除。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class BusinessServiceImplTest {

    private final BusinessRepository repository = mock();
    private final BusinessMapper mapper = mock();
    private final BusinessServiceImpl service = new BusinessServiceImpl(repository, mock(), mock(), mapper);

    @ParameterizedTest
    @ValueSource(longs = {1L, 2L, 3L})
    void rejectsSelfAndDescendants(long parentId) {
        branch();
        final var cmd = new BusinessUpdateCmd();
        cmd.setParentId(parentId);
        assertThatThrownBy(() -> service.update(1L, cmd)).isInstanceOf(BaseException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void allowsMovingAcrossBranchesAndBackToRoot() {
        final var root = branch();
        final var other = new BusinessEntity();
        other.setBusinessId(4L);
        when(repository.findById(4L)).thenReturn(Option.of(other));
        when(repository.save(root)).thenReturn(root);
        when(mapper.toVO(root)).thenReturn(new BusinessVO());
        final var cmd = new BusinessUpdateCmd();
        cmd.setParentId(4L);
        service.update(1L, cmd);
        assertThat(root.getParentId()).isEqualTo(4L);
        service.update(1L, new BusinessUpdateCmd());
        assertThat(root.getParentId()).isNull();
    }

    private BusinessEntity branch() {
        final var root = new BusinessEntity();
        root.setBusinessId(1L);
        final var child = new BusinessEntity();
        child.setBusinessId(2L);
        child.setParentId(1L);
        final var leaf = new BusinessEntity();
        leaf.setBusinessId(3L);
        leaf.setParentId(2L);
        when(repository.findById(1L)).thenReturn(Option.of(root));
        when(repository.findById(2L)).thenReturn(Option.of(child));
        when(repository.findById(3L)).thenReturn(Option.of(leaf));
        return root;
    }

    @Test
    void refusesDeletionWithoutLoadingAllBusinesses() {
        branch();
        when(repository.existsByParentId(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(BaseException.class);
        verify(repository, never()).findAll();
        verify(repository, never()).deleteById(1L);
    }

    @Test
    void attachesSortedChildrenEvenWhenTheyPrecedeTheirParent() {
        final var root = branch();
        root.setSortOrder(3);
        final var early = repository.findById(2L).get();
        early.setSortOrder(1);
        final var late = repository.findById(3L).get();
        late.setParentId(1L);
        late.setSortOrder(2);
        when(repository.findAll()).thenReturn(List.of(late, root, early));
        when(mapper.toVO(any())).thenAnswer(call -> {
            final BusinessEntity entity = call.getArgument(0);
            final var node = new BusinessVO();
            node.setBusinessId(entity.getBusinessId());
            node.setParentId(entity.getParentId());
            return node;
        });
        final var tree = service.tree();
        assertThat(tree).extracting(BusinessVO::getBusinessId).containsExactly(1L);
        assertThat(tree.getFirst().getChildren()).extracting(BusinessVO::getBusinessId).containsExactly(2L, 3L);
    }
}
