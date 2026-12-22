package com.github.zeng.alt.oss;

import io.vavr.control.Option;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * OSS 配置属性。
 * <p>
 * 前缀：{@code oss.s3}
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "oss.s3")
public class OssProperties {

    /** 是否启用 */
    private boolean enabled = false;

    /** 对象存储服务的 URL 或者 file:///d:/data/oss */
    private String endpoint;

    /** 默认桶的公开访问地址，需包含 http 或 https 协议。 */
    private String publicDomain;

    /** 存储后端，默认使用 MinIO。 */
    private StorageType storageType = StorageType.MINIO;

    /** 签名区域，R2 默认 auto，其他后端默认 us-east-1。 */
    private String region;

    /** Access Key */
    private String accessKey;

    /** Secret Key */
    private String secretKey;

    /** 默认存储桶名称 */
    private String bucketName;

    /** 业务别名到实际桶名的映射，未指定或值为空时使用默认桶。 */
    private Map<String, String> buckets = new HashMap<>();

    /** 基础路径（可选，所有文件上传时自动拼接此前缀） */
    private String basePath = "";

    /** MinIO 和 R2 默认使用路径风格访问。 */
    @Getter(AccessLevel.NONE)
    private Boolean pathStyleAccess;

    /** S3 请求体的 aws-chunked 编码，R2 默认关闭。独立于分片上传。 */
    @Getter(AccessLevel.NONE)
    private Boolean chunkedEncodingEnabled;

    /** 最大上传文件大小（字节），默认 100MB */
    private long maxUploadSize = 104_857_600;

    /** 预签名 URL 默认过期时间（秒），默认 600 */
    private int presignedUrlExpiration = 600;

    /** 连接超时（毫秒） */
    private long connectionTimeout = 5000;

    /** 读取超时（毫秒） */
    private long readTimeout = 30000;

    /** 上传分片大小（字节），默认 5MB */
    private int multipartPartSize = 5_242_880;

    /** 启动时检查并创建默认桶。R2 默认复用已授权的桶。 */
    @Getter(AccessLevel.NONE)
    private Boolean autoCreateBucket;

    // ==================== 桶策略 ====================

    /** 是否启用自动桶策略（按文件类型自动分配桶），默认 false */
    private boolean bucketStrategyEnabled = false;

    /** 桶名前缀（自动建桶时使用），默认 {@code app} */
    private String bucketPrefix = "app";

    /** 是否在路径中使用 {@code /年/月/} 日期划分，默认 true */
    private boolean datePathEnabled = true;

    /** 桶名后缀映射（覆盖默认的文件类型后缀），例如 {@code image: pictures, document: files} */
    private Map<String, String> bucketSuffixOverride = new HashMap<>();

    // ==================== 管理端点 ====================

    /** 是否启用管理端点（{@code POST /api/oss/refresh}），默认 false */
    private boolean managementEnabled = false;

    /** 业务别名由调用方约定，未命中的别名不能直接当作实际桶名。 */
    public Option<String> findBucket(String alias) {
        return Option.of(buckets.get(alias)).filter(StringUtils::hasText).map(String::strip);
    }

    public String getRegion() {
        return Objects.requireNonNullElse(region, storageType == StorageType.CLOUDFLARE_R2 ? "auto" : "us-east-1");
    }

    public boolean isPathStyleAccess() {
        return pathStyleAccess != null ? pathStyleAccess
                : storageType == StorageType.MINIO || storageType == StorageType.CLOUDFLARE_R2;
    }

    /**
     * 获取原始的 pathStyleAccess 设置值（可能为 null）。
     */
    public Boolean getPathStyleAccessRaw() {
        return pathStyleAccess;
    }

    public boolean isChunkedEncodingEnabled() {
        return chunkedEncodingEnabled != null ? chunkedEncodingEnabled : storageType != StorageType.CLOUDFLARE_R2;
    }

    public boolean isAutoCreateBucket() {
        return autoCreateBucket != null ? autoCreateBucket : storageType != StorageType.CLOUDFLARE_R2;
    }

    public void setAutoCreateBucket(boolean autoCreateBucket) {
        this.autoCreateBucket = autoCreateBucket;
    }

    /** 空值沿用 S3 地址，公开地址只接受不含凭据、查询串和片段的 HTTP(S) URL。 */
    public void setPublicDomain(String publicDomain) {
        if (!StringUtils.hasText(publicDomain)) {
            this.publicDomain = null;
            return;
        }
        final String address = publicDomain.strip();
        final URI uri = URI.create(address);
        Assert.isTrue(("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                        && uri.getHost() != null && uri.getUserInfo() == null
                        && uri.getQuery() == null && uri.getFragment() == null,
                "oss.s3.public-domain must be an HTTP(S) URL without credentials, query or fragment");
        this.publicDomain = address.endsWith("/") ? address.substring(0, address.length() - 1) : address;
    }
}
