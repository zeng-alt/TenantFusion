package com.github.zeng.alt.event.jdbc;

import io.namastack.outbox.OutboxRecord;
import io.namastack.outbox.OutboxRecordRepository;
import io.namastack.outbox.OutboxRecordStatus;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 使用宿主事务管理器重试失败记录，避免同一连接绑定两个事务管理器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class EventRetryService {
    private final JdbcEventRepository repository;
    private final FailedEventPublications publications;
    private final OutboxRecordRepository outbox;

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Boolean> retry(EventKind kind, String id) {
        return repository.getDetail(kind, id).toEither("事件记录不存在")
                .filterOrElse(detail -> "FAILED".equals(detail.record().status()), ignored -> "仅允许重试失败记录")
                .flatMap(detail -> kind == EventKind.MODULITH ? retryPublication(id) : retryOutbox(detail.record()));
    }

    private Either<String, Boolean> retryPublication(String id) {
        publications.resubmit(ResubmissionOptions.defaults()
                .withFilter(publication -> publication.getIdentifier().toString().equals(id)));
        return Either.right(true);
    }

    private Either<String, Boolean> retryOutbox(EventRecordVO summary) {
        return Option.ofOptional(outbox.findFailedRecords().stream()
                        .filter(record -> record.getId().equals(summary.id())
                                && record.getStatus() == OutboxRecordStatus.FAILED)
                        .findFirst())
                .toEither("事件状态已变化，请刷新列表")
                .map(record -> {
                    // 1.7.3 无单条重新入队 API，公开恢复工厂及原生仓库可保留原处理器和上下文。
                    outbox.save(OutboxRecord.restore(record.getId(), record.getKey(), record.getPayload(),
                            record.getContext(), record.getCreatedAt(), OutboxRecordStatus.NEW, null, 0, null,
                            record.getFailureReason(), record.getPartition(), Instant.now(), record.getHandlerId()));
                    return true;
                });
    }
}
