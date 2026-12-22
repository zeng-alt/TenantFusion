package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.OssFileInfo;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.OssTemplate;
import com.github.zeng.alt.oss.core.OssException;
import com.github.zeng.alt.oss.core.upload.UploadSourceHelper;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.log.LogMessage;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AWS S3 协议 {@link OssTemplate} 实现。
 * <p>
 * 兼容 AWS S3、Cloudflare R2、MinIO 等 S3 协议存储服务。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
@CommonsLog
public class S3OssTemplate implements OssTemplate {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final OssProperties properties;
    private final S3ObjectHelper objects;

    public S3OssTemplate(S3Client s3Client, S3Presigner s3Presigner, OssProperties properties) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.properties = properties;
        this.objects = new S3ObjectHelper(properties);
    }

    @Override
    public String resolveBucketName(String alias) {
        final String bucket = properties.findBucket(alias).getOrElse(properties.getBucketName());
        Assert.hasText(bucket, "Configure oss.s3.bucket-name or an entry in oss.s3.buckets");
        return bucket;
    }

    @Override
    public OssFileInfo upload(InputStream inputStream, String fileName) {
        return upload(inputStream, fileName, null);
    }

    @Override
    public OssFileInfo upload(InputStream inputStream, String fileName, String contentType) {
        return upload(properties.getBucketName(), inputStream, fileName, contentType);
    }

    @Override
    public OssFileInfo upload(byte[] data, String fileName) {
        return upload(data, fileName, null);
    }

    @Override
    public OssFileInfo upload(byte[] data, String fileName, String contentType) {
        return upload(properties.getBucketName(), data, fileName, contentType);
    }

    @Override
    public OssFileInfo upload(File file, String fileName) {
        return put(properties.getBucketName(), fileName, null, RequestBody.fromFile(file));
    }

    @Override
    public OssFileInfo uploadResource(String bucket, Resource source, String name, String contentType) {
        final String target = bucket == null ? properties.getBucketName() : bucket;
        if (source instanceof ByteArrayResource bytes) {
            return upload(target, bytes.getByteArray(), name, contentType);
        }
        if (!source.isFile()) {
            return OssTemplate.super.uploadResource(bucket, source, name, contentType);
        }
        try {
            return put(target, name, contentType, RequestBody.fromFile(source.getFile()));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public InputStream download(String fileName) {
        return download(properties.getBucketName(), fileName);
    }

    @Override
    public InputStream download(String bucketName, String fileName) {
        String fullPath = objects.key(fileName);
        try {
            ResponseInputStream<GetObjectResponse> response = s3Client.getObject(
                    GetObjectRequest.builder()
                            .bucket(bucketName)
                            .key(fullPath)
                            .build()
            );
            return response;
        } catch (NoSuchKeyException e) {
            return null;
        } catch (S3Exception e) {
            throw new OssException("OSS download failed: " + fullPath, e);
        }
    }

    @Override
    public void delete(String fileName) {
        delete(properties.getBucketName(), fileName);
    }

    @Override
    public void delete(List<String> fileNames) {
        List<ObjectIdentifier> keys = fileNames.stream()
                .map(f -> ObjectIdentifier.builder().key(objects.key(f)).build())
                .collect(Collectors.toList());
        try {
            s3Client.deleteObjects(
                    DeleteObjectsRequest.builder()
                            .bucket(properties.getBucketName())
                            .delete(Delete.builder().objects(keys).build())
                            .build()
            );
            log.debug(LogMessage.format("OSS batch delete success: bucket=%s, count=%s", properties.getBucketName(), keys.size()));
        } catch (S3Exception e) {
            throw new OssException("OSS batch delete failed", e);
        }
    }

    @Override
    public boolean exists(String fileName) {
        return exists(properties.getBucketName(), fileName);
    }

    @Override
    public OssFileInfo getFileInfo(String fileName) {
        return getFileInfo(properties.getBucketName(), fileName);
    }

    @Override
    public OssFileInfo getFileInfo(String bucketName, String fileName) {
        String fullPath = objects.key(fileName);
        try {
            HeadObjectResponse response = s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucketName)
                            .key(fullPath)
                            .build()
            );
            return buildFileInfo(bucketName, fullPath, response);
        } catch (NoSuchKeyException e) {
            return null;
        } catch (S3Exception e) {
            throw new OssException("OSS getFileInfo failed: " + fullPath, e);
        }
    }

    @Override
    public String getUrl(String fileName) {
        return getUrl(properties.getBucketName(), fileName);
    }

    @Override
    public String getUrl(String bucketName, String fileName) {
        return exists(bucketName, fileName) ? objects.url(bucketName, objects.key(fileName)) : null;
    }

    @Override
    public List<OssFileInfo> listFiles(String prefix) {
        final String fullPrefix = objects.key(prefix == null ? "" : prefix);
        List<OssFileInfo> result = new ArrayList<>();
        try {
            ListObjectsV2Response response;
            String continuationToken = null;
            do {
                ListObjectsV2Request.Builder builder = ListObjectsV2Request.builder()
                        .bucket(properties.getBucketName())
                        .prefix(fullPrefix);
                if (continuationToken != null) {
                    builder.continuationToken(continuationToken);
                }
                response = s3Client.listObjectsV2(builder.build());
                for (S3Object s3Object : response.contents()) {
                    final var info = objects.fileInfo(properties.getBucketName(), s3Object.key());
                    info.setSize(s3Object.size());
                    info.setEtag(s3Object.eTag());
                    info.setLastModified(s3Object.lastModified() != null
                            ? LocalDateTime.ofInstant(s3Object.lastModified(), ZoneId.systemDefault())
                            : null);
                    result.add(info);
                }
                continuationToken = response.nextContinuationToken();
            } while (response.isTruncated());
            return result;
        } catch (S3Exception e) {
            throw new OssException("OSS listFiles failed, prefix: " + fullPrefix, e);
        }
    }

    @Override
    public void copy(String sourceFileName, String targetFileName) {
        copy(properties.getBucketName(), sourceFileName, properties.getBucketName(), targetFileName);
    }

    @Override
    public void copy(String sourceBucket, String sourceFileName, String targetBucket, String targetFileName) {
        String sourceFullPath = objects.key(sourceFileName);
        String targetFullPath = objects.key(targetFileName);
        try {
            s3Client.copyObject(
                    CopyObjectRequest.builder()
                            .sourceBucket(sourceBucket)
                            .sourceKey(sourceFullPath)
                            .destinationBucket(targetBucket)
                            .destinationKey(targetFullPath)
                            .build()
            );
            log.debug(LogMessage.format("OSS copy success: %s/%s -> %s/%s",
                    sourceBucket, sourceFullPath, targetBucket, targetFullPath));
        } catch (S3Exception e) {
            throw new OssException("OSS copy failed: " + sourceFullPath + " -> " + targetFullPath, e);
        }
    }

    @Override
    public void move(String sourceFileName, String targetFileName) {
        move(properties.getBucketName(), sourceFileName, properties.getBucketName(), targetFileName);
    }

    @Override
    public String presignedGetUrl(String fileName, int expiration) {
        return presignedGetUrl(properties.getBucketName(), fileName, expiration);
    }

    @Override
    public String presignedGetUrl(String bucketName, String fileName, int expiration) {
        String fullPath = objects.key(fileName);
        try {
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(expiration))
                    .getObjectRequest(GetObjectRequest.builder()
                            .bucket(bucketName)
                            .key(fullPath)
                            .build())
                    .build();
            URL url = s3Presigner.presignGetObject(presignRequest).url();
            return url.toString();
        } catch (S3Exception e) {
            throw new OssException("OSS presigned URL generation failed: " + fullPath, e);
        }
    }

    // ==================== 内部辅助方法 ====================

    /**
     * 从 HeadObject 响应构建 OssFileInfo
     */
    private OssFileInfo buildFileInfo(String bucketName, String fullPath, HeadObjectResponse response) {
        final var info = objects.fileInfo(bucketName, fullPath);
        info.setSize(response.contentLength());
        info.setContentType(response.contentType());
        info.setEtag(response.eTag());
        info.setLastModified(response.lastModified() != null
                ? LocalDateTime.ofInstant(response.lastModified(), ZoneId.systemDefault())
                : null);
        return info;
    }

    // ==================== 桶感知操作（用于自动桶策略） ====================

    @Override
    public OssFileInfo upload(String bucketName, InputStream inputStream, String fileName) {
        return upload(bucketName, inputStream, fileName, null);
    }

    @Override
    public OssFileInfo upload(String bucketName, InputStream inputStream, String fileName, String contentType) {
        try (var source = UploadSourceHelper.from(inputStream)) {
            return uploadResource(bucketName, source.resource(), fileName, contentType);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public OssFileInfo upload(String bucketName, byte[] data, String fileName) {
        return upload(bucketName, data, fileName, null);
    }

    @Override
    public OssFileInfo upload(String bucketName, byte[] data, String fileName, String contentType) {
        return put(bucketName, fileName, contentType, RequestBody.fromBytes(data));
    }

    private OssFileInfo put(String bucket, String name, String contentType, RequestBody body) {
        final String key = objects.key(name);
        final var request = PutObjectRequest.builder().bucket(bucket).key(key);
        if (StringUtils.hasText(contentType)) {
            request.contentType(contentType);
        }
        try {
            final var response = s3Client.putObject(request.build(), body);
            final var uploaded = objects.fileInfo(bucket, key);
            uploaded.setContentType(contentType);
            uploaded.setEtag(response.eTag());
            body.optionalContentLength().ifPresent(uploaded::setSize);
            return uploaded;
        } catch (S3Exception error) {
            throw new OssException("OSS upload failed to bucket " + bucket + ": " + key, error);
        }
    }

    @Override
    public boolean exists(String bucketName, String fileName) {
        String fullPath = objects.key(fileName);
        try {
            s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucketName)
                            .key(fullPath)
                            .build()
            );
            return true;
        } catch (S3Exception e) {
            if (e instanceof NoSuchKeyException || e.statusCode() == 404) {
                return false;
            }
            throw new OssException("OSS head failed: " + fullPath, e);
        }
    }

    @Override
    public void delete(String bucketName, String fileName) {
        String fullPath = objects.key(fileName);
        try {
            s3Client.deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(bucketName)
                            .key(fullPath)
                            .build()
            );
            log.debug(LogMessage.format("OSS delete (bucket-aware) success: bucket=%s, key=%s", bucketName, fullPath));
        } catch (S3Exception e) {
            throw new OssException("OSS delete failed from bucket " + bucketName + ": " + fullPath, e);
        }
    }

    @Override
    public void ensureBucketExists(String bucketName) {
        try {
            s3Client.headBucket(b -> b.bucket(bucketName));
            log.debug(LogMessage.format("OSS bucket already exists: %s", bucketName));
        } catch (S3Exception e) {
            if (!(e instanceof NoSuchBucketException) && e.statusCode() != 404) {
                throw new OssException("Failed to check bucket " + bucketName, e);
            }
            s3Client.createBucket(b -> b.bucket(bucketName));
            log.info(LogMessage.format("OSS bucket created: %s", bucketName));
        }
    }

    // ==================== 生命周期管理 ====================

    /**
     * 获取底层 S3Client，用于管理操作。
     */
    public S3Client getS3Client() {
        return s3Client;
    }

    /**
     * 获取底层 S3Presigner。
     */
    public S3Presigner getS3Presigner() {
        return s3Presigner;
    }

    /**
     * 获取当前配置。
     */
    public OssProperties getProperties() {
        return properties;
    }

    /**
     * 优雅关闭底层客户端连接。
     */
    public void destroy() {
        log.info(LogMessage.format("Shutting down OSS connection: bucket=%s, endpoint=%s",
                properties.getBucketName(), properties.getEndpoint()));
        try {
            s3Presigner.close();
        } catch (Exception e) {
            log.warn("Error closing S3Presigner", e);
        }
        try {
            s3Client.close();
        } catch (Exception e) {
            log.warn("Error closing S3Client", e);
        }
    }
}
