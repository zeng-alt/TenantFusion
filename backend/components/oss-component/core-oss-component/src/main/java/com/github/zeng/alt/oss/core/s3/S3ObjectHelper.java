package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.OssFileInfo;
import com.github.zeng.alt.oss.OssProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.utils.http.SdkHttpUtils;

import java.util.Objects;

/**
 * 统一普通上传、分片上传与查询使用的对象键和访问地址。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
final class S3ObjectHelper {

    private final OssProperties properties;

    String key(String fileName) {
        return prefix() + fileName;
    }

    String fileName(String key) {
        final String prefix = prefix();
        return key.startsWith(prefix) ? key.substring(prefix.length()) : key;
    }

    private String prefix() {
        final String base = properties.getBasePath();
        if (!StringUtils.hasText(base)) {
            return "";
        }
        return base.endsWith("/") ? base : base + "/";
    }

    OssFileInfo fileInfo(String bucket, String key) {
        final var file = new OssFileInfo();
        file.setBucketName(bucket);
        file.setFileName(fileName(key));
        file.setUrl(url(bucket, key));
        return file;
    }

    /** 公开域名绑定到默认桶的根目录，不能用于其他桶或预签名请求。 */
    String url(String bucket, String key) {
        final String domain = properties.getPublicDomain();
        final String path = SdkHttpUtils.urlEncodeIgnoreSlashes(key);
        if (domain != null && Objects.equals(properties.getBucketName(), bucket)) {
            return domain + "/" + path;
        }
        final String endpoint = properties.getEndpoint();
        if (endpoint == null) {
            return null;
        }
        final String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        final String root = properties.isPathStyleAccess()
                ? base + "/" + bucket
                : base.replace("://", "://" + bucket + ".");
        return root + "/" + path;
    }
}
