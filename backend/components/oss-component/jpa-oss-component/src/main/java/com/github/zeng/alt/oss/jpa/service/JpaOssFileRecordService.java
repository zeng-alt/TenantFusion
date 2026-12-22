package com.github.zeng.alt.oss.jpa.service;

import com.github.zeng.alt.oss.OssFileInfo;
import com.github.zeng.alt.oss.OssFileRecordService;
import com.github.zeng.alt.oss.jpa.entity.OssFileEntity;
import com.github.zeng.alt.oss.jpa.repository.OssFileRepository;
import io.vavr.control.Option;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.log.LogMessage;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * OSS 文件记录 JPA 实现。
 * <p>
 * 实现 {@link OssFileRecordService} 接口，使用 Spring Data JPA 将文件元数据持久化到数据库。
 * 同时提供扩展查询方法，供 {@link com.github.zeng.alt.oss.jpa.controller.OssFileController} 使用。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 2.0
 */
@CommonsLog
public class JpaOssFileRecordService implements OssFileRecordService {

    private final OssFileRepository repository;

    public JpaOssFileRecordService(OssFileRepository repository) {
        this.repository = repository;
    }

    // ==================== OssFileRecordService 接口实现 ====================

    @Override
    public void saveRecord(OssFileInfo info, String originalFileName) {
        OssFileEntity entity = convert(info, originalFileName, "s3");
        entity.setStatus(0);
        repository.save(entity);
        log.debug(LogMessage.format("OSS file record saved: fileName=%s, size=%s", info.getFileName(), info.getSize()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markDeletedByFileName(String fileName) {
        repository.findByFileName(fileName).forEach(record -> record.setStatus(1));
    }

    @Override
    public Map<String, String> findBucketsByFileNames(List<String> names) {
        return repository.findByFileNameInAndStatus(names, 0).stream()
                .filter(record -> StringUtils.hasText(record.getBucketName()))
                .collect(Collectors.toMap(OssFileEntity::getFileName, OssFileEntity::getBucketName, (first, next) -> first));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markDeletedByFileNames(String bucket, List<String> names) {
        if (!names.isEmpty()) {
            repository.markDeletedInBucket(bucket, names);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordTransfer(String sourceBucket, String source, OssFileInfo target, boolean move) {
        final var originals = repository.findByFileNameInAndStatus(List.of(source), 0).stream()
                .filter(record -> Objects.equals(sourceBucket, Objects.toString(record.getBucketName(), "")))
                .toList();
        final var copied = convert(target, target.getOriginalFileName(), "s3");
        copied.setStatus(0);
        if (!originals.isEmpty()) {
            final var original = originals.getFirst();
            copied.setMd5(original.getMd5());
            copied.setContentType(original.getContentType());
            copied.setFileType(original.getFileType());
            copied.setTenantId(original.getTenantId());
            copied.setStorageType(original.getStorageType());
        }
        repository.markDeletedInBucket(target.getBucketName(), List.of(target.getFileName()));
        repository.save(copied);
        if (move) {
            originals.forEach(record -> record.setStatus(1));
        }
    }

    @Override
    public void cleanUp(LocalDateTime before) {
        List<OssFileEntity> records = repository.findByCreatedDateBefore(before);
        records.forEach(entity -> repository.deleteById(Objects.requireNonNull(entity.getId())));
        log.debug(LogMessage.format("Cleaned up %s OSS file records before %s", records.size(), before));
    }

    @Override
    public OssFileInfo findExistingByMd5(String md5, String userId) {
        if (md5 == null || userId == null) {
            return null;
        }
        List<OssFileEntity> records = repository.findByMd5AndCreatedByAndStatus(md5, userId, 0);
        if (records.isEmpty()) {
            return null;
        }
        OssFileEntity entity = records.get(0);
        OssFileInfo info = new OssFileInfo();
        info.setFileName(entity.getFileName());
        info.setOriginalFileName(entity.getOriginalFileName());
        info.setUrl(entity.getUrl());
        info.setEtag(entity.getEtag());
        info.setMd5(entity.getMd5());
        info.setSize(entity.getFileSize());
        info.setContentType(entity.getContentType());
        info.setBucketName(entity.getBucketName());
        info.setLastModified(entity.getCreatedDate().orElse(null));
        return info;
    }

    // ==================== 扩展查询方法 ====================

    /**
     * 根据 ID 查询文件记录。
     */
    public Option<OssFileEntity> getById(Long fileId) {
        return repository.findById(fileId);
    }

    /**
     * 根据文件名查询记录。
     */
    public List<OssFileEntity> getByFileName(String fileName) {
        return repository.findByFileName(fileName);
    }

    /**
     * 查询所有文件记录。
     */
    public List<OssFileEntity> listAll() {
        return repository.findAll();
    }

    /**
     * 物理删除文件记录。
     */
    public void deleteById(Long fileId) {
        repository.deleteById(fileId);
    }

    /**
     * 标记文件为已删除。
     */
    public void markDeleted(Long fileId) {
        repository.findById(fileId)
                .peek(entity -> {
                    entity.setStatus(1);
                    repository.save(entity);
                });
    }

    /**
     * 获取底层 Repository（供扩展使用）。
     */
    public OssFileRepository getRepository() {
        return repository;
    }

    // ==================== 内部方法 ====================

    /**
     * 将 {@link OssFileInfo} 转换为 {@link OssFileEntity}。
     */
    private OssFileEntity convert(OssFileInfo info, String originalFileName, String storageType) {
        OssFileEntity entity = new OssFileEntity();
        entity.setFileName(info.getFileName());
        entity.setOriginalFileName(originalFileName);
        entity.setFileSize(info.getSize());
        entity.setContentType(info.getContentType());
        entity.setBucketName(info.getBucketName());
        entity.setEtag(info.getEtag());
        entity.setMd5(info.getMd5());
        entity.setUrl(info.getUrl());

        // 提取文件后缀
        if (StringUtils.hasText(originalFileName)) {
            int dotIndex = originalFileName.lastIndexOf('.');
            if (dotIndex > 0) {
                entity.setFileSuffix(originalFileName.substring(dotIndex));
            }
        }

        entity.setStorageType(StringUtils.hasText(storageType) ? storageType : "s3");
        return entity;
    }

    @Override
    public Option<String> findBucketByFileName(String fileName) {
        return Option.ofOptional(repository.findByFileName(fileName).stream()
                .filter(record -> Integer.valueOf(0).equals(record.getStatus()))
                .map(OssFileEntity::getBucketName)
                .filter(StringUtils::hasText)
                .findFirst());
    }
}
