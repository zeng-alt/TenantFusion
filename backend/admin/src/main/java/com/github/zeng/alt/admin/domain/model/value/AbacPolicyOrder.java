package com.github.zeng.alt.admin.domain.model.value;

import com.github.zeng.alt.security.abac.AbacFailure;
import io.vavr.control.Either;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 同一租户、方法权限和阶段下按实际求值顺序排列的策略。
 *
 * @param policyIds 按现有求值顺序排列的策略标识
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPolicyOrder(List<Long> policyIds) {
    public AbacPolicyOrder {
        policyIds = List.copyOf(policyIds);
    }

    /** 将指定策略移动到从 1 开始的位置。 */
    public Either<AbacFailure, AbacPolicyOrder> move(Long policyId, int position) {
        final int currentIndex = policyIds.indexOf(policyId);
        if (currentIndex < 0) {
            return Either.left(new AbacFailure("POLICY_NOT_FOUND", "当前方法权限和授权阶段下不存在该策略"));
        }
        if (position < 1 || position > policyIds.size()) {
            return Either.left(new AbacFailure("INVALID_POLICY_POSITION", "目标位置超出当前阶段的策略数量"));
        }
        if (currentIndex == position - 1) {
            return Either.right(this);
        }
        final var reordered = new ArrayList<>(policyIds);
        reordered.add(position - 1, reordered.remove(currentIndex));
        return Either.right(new AbacPolicyOrder(reordered));
    }

    /** 为当前队列分配连续位置，亦用于策略移出后的补位。 */
    public Map<Long, Integer> positions() {
        return IntStream.range(0, policyIds.size()).boxed()
                .collect(Collectors.toUnmodifiableMap(policyIds::get, index -> index + 1));
    }
}
