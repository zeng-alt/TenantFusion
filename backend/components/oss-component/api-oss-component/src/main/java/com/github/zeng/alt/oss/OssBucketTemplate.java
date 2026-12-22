package com.github.zeng.alt.oss;

import io.vavr.control.Option;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.io.InputStream;

/**
 * 按业务别名访问对象。每次操作从当前模板解析桶名，复用模板时也能跟随连接刷新。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class OssBucketTemplate {
    private final OssTemplate template;
    private final String alias;

    public String getBucketName() {
        return template.resolveBucketName(alias);
    }

    public OssFileInfo upload(byte[] bytes, String key) {
        return template.upload(getBucketName(), bytes, key);
    }

    public OssFileInfo upload(byte[] bytes, String key, String contentType) {
        return template.upload(getBucketName(), bytes, key, contentType);
    }

    public OssFileInfo upload(InputStream stream, String key) {
        return template.upload(getBucketName(), stream, key);
    }

    public OssFileInfo upload(InputStream stream, String key, String contentType) {
        return template.upload(getBucketName(), stream, key, contentType);
    }

    /** 对象存在时由调用方关闭返回的输入流。 */
    public Option<InputStream> download(String key) {
        return Option.of(template.download(getBucketName(), key));
    }

    public boolean exists(String key) {
        return template.exists(getBucketName(), key);
    }

    public Option<OssFileInfo> getFileInfo(String key) {
        return Option.of(template.getFileInfo(getBucketName(), key));
    }

    public Option<String> getUrl(String key) {
        return Option.of(template.getUrl(getBucketName(), key));
    }

    /** 生成临时访问地址，有效期单位为秒。 */
    public Option<String> presignedGetUrl(String key, int expiration) {
        return Option.of(template.presignedGetUrl(getBucketName(), key, expiration));
    }

    public void delete(String key) {
        template.delete(getBucketName(), key);
    }
}
