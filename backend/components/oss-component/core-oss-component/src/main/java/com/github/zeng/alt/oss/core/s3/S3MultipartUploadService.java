package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.*;
import com.github.zeng.alt.oss.core.OssException;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.log.LogMessage;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 基于 AWS S3 的多部分上传服务实现。
 * <p>
 * 使用 S3 Multipart Upload API 实现大文件分片上传与断点续传。
 * 上传中断后，客户端可调用 {@link #listParts(String)} 查询已上传的分片，
 * 仅重新上传缺失的分片，最后调用 {@link #completeUpload} 完成合并。
 * <p>
 * 线程安全：每个 uploadId 对应独立的 S3 上传会话，无共享状态。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
@CommonsLog
public class S3MultipartUploadService implements MultipartUploadService {

    private final Supplier<S3Client> client;
    private final OssProperties properties;

    public S3MultipartUploadService(S3Client s3Client, OssProperties properties) {
        this(() -> s3Client, properties);
    }

    /** 每次操作获取当前连接，刷新后不再使用旧客户端。 */
    public S3MultipartUploadService(Supplier<S3Client> client, OssProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    // ==================== 初始化 ====================

    @Override
    public String initiateUpload(String originalFileName, String contentType, Long totalSize) {
        String bucketName = properties.getBucketName();
        String fileName = buildFullPath(originalFileName);

        CreateMultipartUploadRequest.Builder builder = CreateMultipartUploadRequest.builder()
                .bucket(bucketName)
                .key(fileName);

        if (StringUtils.hasText(contentType)) {
            builder.contentType(contentType);
        }
        if (totalSize != null) {
            try {
                builder.metadata(java.util.Map.of("total-size", totalSize.toString()));
            } catch (Exception e) {
                // 忽略不支持的元数据
            }
        }

        CreateMultipartUploadResponse response = client.get().createMultipartUpload(builder.build());
        String uploadId = response.uploadId();

        log.info(LogMessage.format("Multipart upload initiated: bucket=%s, key=%s, uploadId=%s, totalSize=%s",
                bucketName, fileName, uploadId, totalSize));
        return uploadId;
    }

    // ==================== 分片上传 ====================

    @Override
    public UploadPartInfo uploadPart(String uploadId, int partNumber, long partSize, InputStream data) {
        String bucketName = properties.getBucketName();
        String fileName = resolveKeyByUploadId(uploadId);
        if (fileName == null) {
            throw new OssException("Cannot resolve file key for uploadId: " + uploadId
                    + ". Ensure the upload was initiated via this service.");
        }

        try {
            UploadPartRequest request = UploadPartRequest.builder()
                    .bucket(bucketName)
                    .key(fileName)
                    .uploadId(uploadId)
                    .partNumber(partNumber)
                    .contentLength(partSize)
                    .build();

            UploadPartResponse response = client.get().uploadPart(
                    request, RequestBody.fromInputStream(data, partSize));

            UploadPartInfo info = new UploadPartInfo(uploadId, partNumber, response.eTag(), partSize);
            log.debug(LogMessage.format("Part uploaded: uploadId=%s, partNumber=%s, etag=%s", uploadId, partNumber, response.eTag()));
            return info;
        } catch (S3Exception e) {
            throw new OssException("Failed to upload part " + partNumber + " for upload " + uploadId, e);
        }
    }

    // ==================== 完成 / 取消 ====================

    @Override
    public OssFileInfo completeUpload(String uploadId, String bucketHint, String nameHint,
                                      List<UploadPartInfo> completedParts) {
        // S3 会话绑定初始化时的桶和完整对象键，完成请求不允许重新指定目标。
        final String bucketName = properties.getBucketName();
        final String fullPath = resolveKeyByUploadId(uploadId);
        if (fullPath == null) {
            throw new OssException("Multipart upload not found: " + uploadId);
        }
        final List<UploadPartInfo> parts = completedParts == null || completedParts.isEmpty()
                ? listParts(uploadId, fullPath) : completedParts;

        List<CompletedPart> completedSdkParts = parts.stream()
                .map(p -> CompletedPart.builder()
                        .partNumber(p.getPartNumber())
                        .eTag(p.getEtag())
                        .build())
                .collect(Collectors.toList());

        CompleteMultipartUploadRequest request = CompleteMultipartUploadRequest.builder()
                .bucket(bucketName)
                .key(fullPath)
                .uploadId(uploadId)
                .multipartUpload(CompletedMultipartUpload.builder()
                        .parts(completedSdkParts)
                        .build())
                .build();

        CompleteMultipartUploadResponse response = client.get().completeMultipartUpload(request);

        log.info(LogMessage.format("Multipart upload completed: bucket=%s, key=%s, uploadId=%s, etag=%s",
                bucketName, fullPath, uploadId, response.eTag()));

        OssFileInfo info = new OssFileInfo();
        info.setFileName(stripBasePath(fullPath));
        info.setEtag(response.eTag());
        info.setBucketName(bucketName);
        info.setUrl(buildObjectUrl(bucketName, fullPath));
        info.setSize(parts.stream().mapToLong(UploadPartInfo::getSize).sum());
        return info;
    }

    @Override
    public void abortUpload(String uploadId) {
        String key = resolveKeyByUploadId(uploadId);
        if (key == null) {
            log.warn(LogMessage.format("Cannot abort upload %s: upload not found or already completed", uploadId));
            return;
        }
        String bucketName = properties.getBucketName();

        try {
            client.get().abortMultipartUpload(AbortMultipartUploadRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .uploadId(uploadId)
                    .build());
            log.info(LogMessage.format("Multipart upload aborted: bucket=%s, key=%s, uploadId=%s", bucketName, key, uploadId));
        } catch (S3Exception e) {
            throw new OssException("Failed to abort multipart upload: " + uploadId, e);
        }
    }

    // ==================== 查询 ====================

    @Override
    public List<UploadPartInfo> listParts(String uploadId) {
        String key = resolveKeyByUploadId(uploadId);
        return key == null ? List.of() : listParts(uploadId, key);
    }

    private List<UploadPartInfo> listParts(String uploadId, String key) {
        String bucketName = properties.getBucketName();

        List<UploadPartInfo> result = new ArrayList<>();
        Integer partNumberMarker = null;
        boolean isTruncated;
        try {
            do {
                ListPartsRequest.Builder builder = ListPartsRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .uploadId(uploadId);
                if (partNumberMarker != null) {
                    builder.partNumberMarker(partNumberMarker);
                }
                ListPartsResponse response = client.get().listParts(builder.build());
                for (Part part : response.parts()) {
                    UploadPartInfo info = new UploadPartInfo(
                            uploadId, part.partNumber(), part.eTag(), part.size());
                    if (part.lastModified() != null) {
                        info.setLastModified(LocalDateTime.ofInstant(
                                part.lastModified(), ZoneId.systemDefault()));
                    }
                    result.add(info);
                }
                isTruncated = Boolean.TRUE.equals(response.isTruncated());
                if (isTruncated && !response.parts().isEmpty()) {
                    partNumberMarker = response.parts().getLast().partNumber();
                } else {
                    partNumberMarker = null;
                }
            } while (isTruncated);
            log.debug(LogMessage.format("Listed parts for uploadId=%s: count=%s", uploadId, result.size()));
            return result;
        } catch (S3Exception e) {
            throw new OssException("Failed to list parts for upload: " + uploadId, e);
        }
    }

    @Override
    public UploadSessionInfo getUploadStatus(String uploadId) {
        final String key = resolveKeyByUploadId(uploadId);
        if (key == null) {
            return null;
        }
        final var parts = listParts(uploadId, key);
        final var session = new UploadSessionInfo();
        session.setUploadId(uploadId);
        session.setBucketName(properties.getBucketName());
        session.setFileName(stripBasePath(key));
        session.setUploadStatus(parts.isEmpty() ? "INITIATED" : "IN_PROGRESS");
        session.setUploadedSize(parts.stream().mapToLong(UploadPartInfo::getSize).sum());
        return session;
    }

    private String resolveKeyByUploadId(String uploadId) {
        String bucketName = properties.getBucketName();
        String keyMarker = null;
        String uploadIdMarker = null;
        try {
            do {
                ListMultipartUploadsRequest.Builder builder = ListMultipartUploadsRequest.builder()
                        .bucket(bucketName);
                if (keyMarker != null) {
                    builder.keyMarker(keyMarker);
                }
                if (uploadIdMarker != null) {
                    builder.uploadIdMarker(uploadIdMarker);
                }
                ListMultipartUploadsResponse response = client.get().listMultipartUploads(builder.build());
                for (MultipartUpload upload : response.uploads()) {
                    if (upload.uploadId().equals(uploadId)) {
                        return upload.key();
                    }
                }
                keyMarker = response.nextKeyMarker();
                uploadIdMarker = response.nextUploadIdMarker();
            } while (keyMarker != null);
            return null;
        } catch (S3Exception e) {
            throw new OssException("Failed to look up multipart upload", e);
        }
    }

    private String buildFullPath(String fileName) {
        String basePath = properties.getBasePath();
        if (!StringUtils.hasText(basePath)) {
            return fileName;
        }
        String normalizedBase = basePath.endsWith("/") ? basePath : basePath + "/";
        return normalizedBase + fileName;
    }

    private String stripBasePath(String fullPath) {
        String basePath = properties.getBasePath();
        if (!StringUtils.hasText(basePath) || !fullPath.startsWith(basePath)) {
            return fullPath;
        }
        String stripped = fullPath.substring(basePath.length());
        return stripped.startsWith("/") ? stripped.substring(1) : stripped;
    }

    private String buildObjectUrl(String bucketName, String fullPath) {
        String endpoint = properties.getEndpoint();
        if (endpoint == null) {
            return null;
        }
        String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        if (properties.isPathStyleAccess()) {
            return base + "/" + bucketName + "/" + fullPath;
        } else {
            return base.replace("://", "://" + bucketName + ".") + "/" + fullPath;
        }
    }
}
