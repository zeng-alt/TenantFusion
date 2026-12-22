package com.github.zeng.alt.oss;

import io.vavr.control.Option;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OSS 文件记录持久化服务接口。
 * <p>
 * 当引入 {@code jpa-oss-component} 或 {@code jdbc-oss-component} 等持久化模块时，
 * 其实现会自动与 {@link OssTemplate} 集成，在上传/删除等操作时同步记录文件元数据到数据库。
 * <p>
 * 引入持久化模块后：
 * <ul>
 *   <li>{@code OssTemplate.upload()} → 上传文件 + 自动写入记录</li>
 *   <li>{@code OssTemplate.delete()} → 删除文件 + 自动标记/删除记录</li>
 * </ul>
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
public interface OssFileRecordService {

    /**
     * 保存文件上传记录。
     *
     * @param info            上传返回的文件信息
     * @param originalFileName 原始文件名
     */
    void saveRecord(OssFileInfo info, String originalFileName);

    /**
     * 根据文件名标记文件记录为已删除（软删除）。
     *
     * @param fileName 文件名
     */
    void markDeletedByFileName(String fileName);

    /**
     * 清理指定时间之前创建的过期文件记录。
     *
     * @param before 时间界限
     */
    void cleanUp(LocalDateTime before);

    /**
     * 根据 MD5 和用户查找已存在的有效文件记录（用于去重）。
     *
     * @param md5    文件 MD5 哈希
     * @param userId 用户标识（createdBy）
     * @return 已有的文件信息，不存在返回 {@code null}
     */
    OssFileInfo findExistingByMd5(String md5, String userId);

    /** 查找活动记录的实际存储桶，旧实现未记录时退回默认桶。 */
    default Option<String> findBucketByFileName(String fileName) {
        return Option.none();
    }

    /** 批量查找活动文件的实际存储桶。 */
    default Map<String, String> findBucketsByFileNames(List<String> names) {
        final var buckets = new HashMap<String, String>();
        names.forEach(name -> findBucketByFileName(name).forEach(bucket -> buckets.put(name, bucket)));
        return buckets;
    }

    /** 只标记在指定桶内已成功删除的对象。 */
    default void markDeletedByFileNames(String bucket, List<String> names) {
        names.forEach(this::markDeletedByFileName);
    }

    /** 存储操作成功后同步目标记录及源文件状态。 */
    default void recordTransfer(String sourceBucket, String source, OssFileInfo target, boolean move) {
        saveRecord(target, target.getOriginalFileName());
        if (move) {
            markDeletedByFileNames(sourceBucket, List.of(source));
        }
    }
}
