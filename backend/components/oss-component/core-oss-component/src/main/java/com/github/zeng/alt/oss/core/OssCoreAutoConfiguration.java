package com.github.zeng.alt.oss.core;

import com.github.zeng.alt.oss.*;
import com.github.zeng.alt.oss.core.aot.OssRuntimeHints;
import com.github.zeng.alt.oss.core.local.FileSystemOssTemplate;
import com.github.zeng.alt.oss.core.s3.S3MultipartUploadService;
import com.github.zeng.alt.oss.core.s3.S3OssTemplate;
import com.github.zeng.alt.oss.core.upload.UploadController;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.core.log.LogMessage;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * OSS 核心自动配置。
 * <p>
 * 根据 {@link StorageType} 自动选择底层存储实现：
 * <ul>
 *   <li><b>S3 兼容类型</b>（MINIO / AWS_S3 / ALIYUN_OSS / TENCENT_COS / HUAWEI_OBS）：
 *       使用 {@link DefaultOssConnectionManager} + {@link S3OssTemplate}，基于 AWS S3 协议</li>
 *   <li><b>本地文件系统</b>（FILE）：
 *       使用 {@link FileSystemOssTemplate}，基于 {@code file://} 协议</li>
 * </ul>
 * <p>
 * 同时注册以下可选组件：
 * <ul>
 *   <li>{@link DefaultBucketStrategy} — 自动桶策略（按文件类型分桶 + 按日期分路径）</li>
 *   <li>{@link S3MultipartUploadService} — 分片上传与断点续传（仅 S3 类型）</li>
 *   <li>{@link DefaultThumbnailService} — 图片缩略图生成</li>
 * </ul>
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 3.0
 */
@CommonsLog
@AutoConfiguration
@ConditionalOnProperty(prefix = "oss.s3", name = "enabled", havingValue = "true", matchIfMissing = false)
@EnableConfigurationProperties({OssProperties.class, ThumbnailProperties.class})
@ImportRuntimeHints(OssRuntimeHints.class)
public class OssCoreAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "oss.s3", name = "storage-type", havingValue = "file")
    public OssTemplate fileSystemOssTemplate(OssProperties properties) {
        return new FileSystemOssTemplate(properties);
    }

    @Bean(destroyMethod = "destroy")
    @ConditionalOnClass(S3Client.class)
    @ConditionalOnMissingBean({OssTemplate.class, OssConnectionManager.class})
    public OssConnectionManager ossConnectionManager(ObjectProvider<OssProperties> properties) {
        return new DefaultOssConnectionManager(properties::getObject, properties.getObject());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(OssConnectionManager.class)
    public OssTemplate ossTemplate(OssConnectionManager manager, OssProperties properties) {
        final var template = manager.getTemplate();
        if (properties.isAutoCreateBucket() && properties.getBucketName() != null) {
            template.ensureBucketExists(properties.getBucketName());
        }
        return template;
    }

    // ==================== 自动桶策略 ====================

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "oss.s3", name = "bucket-strategy-enabled", havingValue = "true")
    public BucketStrategy bucketStrategy(OssProperties properties) {
        log.info(LogMessage.format("OSS bucket strategy enabled: prefix=%s, datePath=%s",
                properties.getBucketPrefix(), properties.isDatePathEnabled()));
        return new DefaultBucketStrategy(properties);
    }

    // ==================== 分片上传 / 断点续传（仅 S3） ====================

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(S3Client.class)
    @ConditionalOnProperty(prefix = "oss.s3.upload", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnBean(OssConnectionManager.class)
    public MultipartUploadService multipartUploadService(OssConnectionManager manager, OssProperties properties) {
        return new S3MultipartUploadService(() -> resolveS3Client(manager), properties);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnBean(MultipartUploadService.class)
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "oss.s3.upload", name = "enabled", havingValue = "true", matchIfMissing = true)
    public UploadController uploadController(MultipartUploadService service, OssProperties properties) {
        return new UploadController(service, properties);
    }

    // ==================== 缩略图生成 ====================

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "oss.thumbnail", name = "enabled", havingValue = "true", matchIfMissing = true)
    public DefaultThumbnailService thumbnailService(ThumbnailProperties thumbnailProperties) {
        return new DefaultThumbnailService(thumbnailProperties);
    }

    private static S3Client resolveS3Client(OssConnectionManager manager) {
        final OssTemplate template = manager.getTemplate();
        final OssTemplate current = template instanceof RefreshableOssTemplate refreshable
                ? refreshable.getDelegate() : template;
        if (current instanceof S3OssTemplate s3) {
            return s3.getS3Client();
        }
        throw new IllegalStateException("分片上传需要 S3 连接");
    }
}
