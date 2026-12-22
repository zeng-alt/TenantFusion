package com.github.zeng.alt.oss.jpa.service;

import com.github.zeng.alt.oss.*;
import com.github.zeng.alt.oss.core.upload.UploadSourceHelper;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.log.LogMessage;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 持久化增强的 {@link OssTemplate} 装饰器。
 * <p>
 * 在真实的 {@link OssTemplate} 操作之上自动叠加文件记录持久化、MD5 去重、
 * 自动桶策略（按类型分桶 + 按日期分路径）和图片缩略图生成能力：
 * <ul>
 *   <li>上传前计算文件 MD5，检查同一用户是否已上传过相同文件</li>
 *   <li>已存在 → 直接返回已有文件记录（跳过 S3 上传，防止重复存储与计费）</li>
 *   <li>不存在 → 按桶策略确定桶和路径 → S3 上传 + 生成缩略图 + 自动写入记录</li>
 *   <li>删除 → S3 删除 + 自动标记数据库记录为已删除</li>
 * </ul>
 * <p>
 * 当引入 {@code jpa-oss-component} 时，由 {@code JpaOssAutoConfiguration} 自动注册为
 * 主要的 {@link OssTemplate} Bean，对业务代码透明。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 3.0
 */
@CommonsLog
public class PersistingOssTemplate implements OssTemplate {

    private final OssTemplate delegate;
    private final OssFileRecordService recordService;
    private final UserIdProvider userIdProvider;
    private final BucketStrategy bucketStrategy;
    private final ThumbnailService thumbnailService;
    private final ThumbnailProperties thumbnailProperties;

    /**
     * 完整构造函数。
     *
     * @param delegate            底层 S3 操作模板
     * @param recordService       文件记录持久化服务
     * @param userIdProvider      当前用户 ID 提供者
     * @param bucketStrategy      桶策略（可为 {@code null}）
     * @param thumbnailService    缩略图生成服务（可为 {@code null}）
     * @param thumbnailProperties 缩略图配置
     */
    public PersistingOssTemplate(OssTemplate delegate, OssFileRecordService recordService,
                                  UserIdProvider userIdProvider,
                                  BucketStrategy bucketStrategy,
                                  ThumbnailService thumbnailService,
                                  ThumbnailProperties thumbnailProperties) {
        this.delegate = delegate;
        this.recordService = recordService;
        this.userIdProvider = userIdProvider;
        this.bucketStrategy = bucketStrategy;
        this.thumbnailService = thumbnailService;
        this.thumbnailProperties = thumbnailProperties;
    }

    @Override
    public String resolveBucketName(String alias) {
        return delegate.resolveBucketName(alias);
    }

    // ==================== 上传（MD5 去重 + 桶策略 + 缩略图） ====================

    @Override
    public OssFileInfo upload(InputStream inputStream, String fileName) {
        return upload(inputStream, fileName, null);
    }

    @Override
    public OssFileInfo upload(InputStream inputStream, String fileName, String contentType) {
        try (var source = UploadSourceHelper.from(inputStream)) {
            return uploadWithEnhancements(source.resource(), fileName, contentType);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public OssFileInfo upload(byte[] data, String fileName) {
        return upload(data, fileName, null);
    }

    @Override
    public OssFileInfo upload(byte[] data, String fileName, String contentType) {
        return uploadWithEnhancements(new ByteArrayResource(data), fileName, contentType);
    }

    @Override
    public OssFileInfo upload(File file, String fileName) {
        return uploadWithEnhancements(new FileSystemResource(file), fileName, null);
    }

    private OssFileInfo uploadWithEnhancements(Resource source, String fileName, String contentType) {
        final String md5;
        try (var stream = source.getInputStream()) {
            md5 = DigestUtils.md5DigestAsHex(stream);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        final String userId = userIdProvider.getUserId();
        if (userId != null) {
            final var existing = recordService.findExistingByMd5(md5, userId);
            if (existing != null) {
                return existing;
            }
        }
        final String original = extractOriginalName(fileName);
        final FileType type = FileType.detect(original, contentType);
        final String mime = contentType == null ? detectMimeType(original, type) : contentType;
        final String bucket = bucketStrategy == null ? null : bucketStrategy.determineBucketName(original, mime, type);
        final String key = bucketStrategy == null ? fileName : bucketStrategy.determinePathPrefix(original, type) + fileName;
        if (bucket != null) {
            delegate.ensureBucketExists(bucket);
        }
        final var uploaded = delegate.uploadResource(bucket, source, key, mime);
        uploaded.setMd5(md5);
        uploaded.setOriginalFileName(original);
        if (type.isImage()) {
            generateThumbnail(source, key, mime);
        }
        recordService.saveRecord(uploaded, original);
        return uploaded;
    }

    private void generateThumbnail(Resource source, String key, String mime) {
        if (thumbnailService == null || thumbnailProperties == null || !thumbnailProperties.isEnabled()) {
            return;
        }
        try {
            if (source.contentLength() > 0) {
                thumbnailService.generateThumbnail(source, key, mime, delegate, bucketStrategy);
            }
        } catch (Exception error) {
            log.warn(LogMessage.format("Failed to generate thumbnail for %s", key), error);
        }
    }

    // ==================== 下载 ====================

    @Override
    public InputStream download(String fileName) {
        return recordService.findBucketByFileName(fileName).fold(
                () -> delegate.download(fileName),
                bucket -> delegate.download(bucket, fileName)
        );
    }

    // ==================== 删除（自动标记记录） ====================

    @Override
    public void delete(String fileName) {
        delete(List.of(fileName));
    }

    @Override
    public void delete(List<String> fileNames) {
        if (fileNames.isEmpty()) {
            return;
        }
        final var buckets = recordService.findBucketsByFileNames(fileNames);
        fileNames.stream().distinct().collect(Collectors.groupingBy(
                name -> buckets.getOrDefault(name, ""), LinkedHashMap::new, Collectors.toList()
        )).forEach(this::deleteFromBucket);
    }

    private void deleteFromBucket(String bucket, List<String> names) {
        final var deleted = new ArrayList<String>();
        try {
            for (final String name : names) {
                if (bucket.isEmpty()) {
                    delegate.delete(name);
                } else {
                    delegate.delete(bucket, name);
                }
                deleted.add(name);
            }
        } finally {
            if (!deleted.isEmpty()) {
                recordService.markDeletedByFileNames(bucket, deleted);
            }
        }
    }

    @Override
    public boolean exists(String fileName) {
        return recordService.findBucketByFileName(fileName).fold(
                () -> delegate.exists(fileName),
                bucket -> delegate.exists(bucket, fileName)
        );
    }

    @Override
    public OssFileInfo getFileInfo(String fileName) {
        return recordService.findBucketByFileName(fileName).fold(
                () -> delegate.getFileInfo(fileName),
                bucket -> delegate.getFileInfo(bucket, fileName)
        );
    }

    @Override
    public String getUrl(String fileName) {
        return recordService.findBucketByFileName(fileName).fold(
                () -> delegate.getUrl(fileName),
                bucket -> delegate.getUrl(bucket, fileName)
        );
    }

    @Override
    public List<OssFileInfo> listFiles(String prefix) {
        return delegate.listFiles(prefix);
    }

    // ==================== 其他操作 ====================

    @Override
    public void copy(String source, String target) {
        transfer(source, target, false);
    }

    @Override
    public void move(String source, String target) {
        transfer(source, target, true);
    }

    private void transfer(String source, String target, boolean move) {
        if (source.equals(target)) {
            return;
        }
        final var buckets = recordService.findBucketsByFileNames(List.of(source, target));
        final String sourceBucket = buckets.get(source);
        if (sourceBucket != null) {
            transfer(sourceBucket, source, buckets.getOrDefault(target, sourceBucket), target, move);
            return;
        }
        if (move) {
            delegate.move(source, target);
        } else {
            delegate.copy(source, target);
        }
        recordTransfer("", source, delegate.getFileInfo(target), move);
    }

    @Override
    public void copy(String sourceBucket, String source, String targetBucket, String target) {
        transfer(sourceBucket, source, targetBucket, target, false);
    }

    @Override
    public void move(String sourceBucket, String source, String targetBucket, String target) {
        transfer(sourceBucket, source, targetBucket, target, true);
    }

    private void transfer(String sourceBucket, String source, String targetBucket, String target, boolean move) {
        if (sourceBucket.equals(targetBucket) && source.equals(target)) {
            return;
        }
        if (move) {
            delegate.move(sourceBucket, source, targetBucket, target);
        } else {
            delegate.copy(sourceBucket, source, targetBucket, target);
        }
        recordTransfer(sourceBucket, source, delegate.getFileInfo(targetBucket, target), move);
    }

    private void recordTransfer(String sourceBucket, String source, OssFileInfo target, boolean move) {
        target.setOriginalFileName(extractOriginalName(target.getFileName()));
        recordService.recordTransfer(sourceBucket, source, target, move);
    }

    @Override
    public String presignedGetUrl(String fileName, int expiration) {
        return recordService.findBucketByFileName(fileName).fold(
                () -> delegate.presignedGetUrl(fileName, expiration),
                bucket -> delegate.presignedGetUrl(bucket, fileName, expiration)
        );
    }

    // ==================== 桶感知操作 ====================

    @Override
    public OssFileInfo upload(String bucketName, InputStream inputStream, String fileName) {
        return delegate.upload(bucketName, inputStream, fileName);
    }

    @Override
    public OssFileInfo upload(String bucketName, InputStream inputStream, String fileName, String contentType) {
        return delegate.upload(bucketName, inputStream, fileName, contentType);
    }

    @Override
    public OssFileInfo upload(String bucketName, byte[] data, String fileName) {
        return delegate.upload(bucketName, data, fileName);
    }

    @Override
    public OssFileInfo upload(String bucketName, byte[] data, String fileName, String contentType) {
        return delegate.upload(bucketName, data, fileName, contentType);
    }

    @Override
    public boolean exists(String bucketName, String fileName) {
        return delegate.exists(bucketName, fileName);
    }

    @Override
    public void delete(String bucketName, String fileName) {
        delegate.delete(bucketName, fileName);
    }

    @Override
    public void ensureBucketExists(String bucketName) {
        delegate.ensureBucketExists(bucketName);
    }

    // ==================== 内部方法 ====================

    private String extractOriginalName(String fileName) {
        return Objects.requireNonNullElse(StringUtils.getFilename(fileName), "");
    }

    private String detectMimeType(String fileName, FileType type) {
        final String extension = StringUtils.getFilenameExtension(fileName);
        return switch (Objects.requireNonNullElse(extension, "").toLowerCase(Locale.ROOT)) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "bmp" -> "image/bmp";
            case "svg" -> "image/svg+xml";
            case "ico" -> "image/x-icon";
            case "pdf" -> "application/pdf";
            case "doc", "docx" -> "application/msword";
            case "xls", "xlsx" -> "application/vnd.ms-excel";
            case "ppt", "pptx" -> "application/vnd.ms-powerpoint";
            case "txt" -> "text/plain";
            case "csv" -> "text/csv";
            case "zip" -> "application/zip";
            case "rar" -> "application/vnd.rar";
            case "tar" -> "application/x-tar";
            case "gz" -> "application/gzip";
            case "wav" -> "audio/wav";
            case "ogg" -> "audio/ogg";
            case "flac" -> "audio/flac";
            case "aac" -> "audio/aac";
            case "avi" -> "video/x-msvideo";
            case "mkv" -> "video/x-matroska";
            case "webm" -> "video/webm";
            case "mov" -> "video/quicktime";
            default -> switch (type) {
                case IMAGE -> "image/jpeg";
                case DOCUMENT, ARCHIVE -> "application/octet-stream";
                case AUDIO -> "audio/mpeg";
                case VIDEO -> "video/mp4";
                case OTHER -> null;
            };
        };
    }

    @Override
    public InputStream download(String bucketName, String fileName) {
        return delegate.download(bucketName, fileName);
    }

    @Override
    public OssFileInfo getFileInfo(String bucketName, String fileName) {
        return delegate.getFileInfo(bucketName, fileName);
    }

    @Override
    public String getUrl(String bucketName, String fileName) {
        return delegate.getUrl(bucketName, fileName);
    }

    @Override
    public String presignedGetUrl(String bucketName, String fileName, int expiration) {
        return delegate.presignedGetUrl(bucketName, fileName, expiration);
    }
}
