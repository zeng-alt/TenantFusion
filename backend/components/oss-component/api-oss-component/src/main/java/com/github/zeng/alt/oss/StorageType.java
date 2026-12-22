package com.github.zeng.alt.oss;

import java.util.Arrays;

/**
 * 对象存储类型。
 * <p>
 * 区分底层存储实现方式，用于自动选择对应的 {@link OssTemplate} 实现。
 * FILE 使用本地文件系统，其余类型共享 S3 协议实现。
 *
 * @author zengJiaJun
 * @since 2026-07-02
 * @version 1.0
 */
public enum StorageType {

    /** 本地文件系统，endpoint 格式：file:///d:/data/oss */
    FILE("file"),

    /** MinIO */
    MINIO("minio"),

    /** AWS S3 */
    AWS_S3("aws"),

    /** 阿里云 OSS */
    ALIYUN_OSS("aliyun"),

    /** 腾讯云 COS */
    TENCENT_COS("tencent"),

    /** 华为云 OBS */
    HUAWEI_OBS("huawei"),

    /** Cloudflare R2 */
    CLOUDFLARE_R2("r2");

    private final String value;

    StorageType(String value) {
        this.value = value;
    }

    /**
     * 获取存储类型的简写，Spring Boot 配置使用枚举名。
     */
    public String getValue() {
        return value;
    }

    /**
     * 判断是否为 S3 协议兼容类型。
     */
    public boolean isS3Compatible() {
        return this != FILE;
    }

    /**
     * 根据配置值解析枚举。
     *
     * @param value 配置值，如 {@code file}、{@code minio}、{@code aws} 等
     * @return 对应的枚举，无法识别时返回 {@code MINIO}
     */
    public static StorageType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return MINIO;
        }
        final String name = value.trim();
        return Arrays.stream(values())
                .filter(type -> type.value.equalsIgnoreCase(name) || type.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(MINIO);
    }
}
