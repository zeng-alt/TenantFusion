package com.github.zeng.alt.oss.core;

import com.github.zeng.alt.oss.MultipartUploadService;
import com.github.zeng.alt.oss.OssConnectionManager;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.OssTemplate;
import com.github.zeng.alt.oss.StorageType;
import com.github.zeng.alt.oss.core.config.OssConfigRefreshAutoConfiguration;
import com.github.zeng.alt.oss.core.s3.S3OssTemplate;
import com.github.zeng.alt.oss.core.upload.UploadController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;

import java.net.URI;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * OssCoreAutoConfiguration 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class OssCoreAutoConfigurationTest {
    @Test
    void r2UsesAnExistingBucketAndSignsWithTheApiEndpoint() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(OssCoreAutoConfiguration.class))
                .withPropertyValues(
                        "oss.s3.enabled=true",
                        "oss.s3.storage-type=CLOUDFLARE_R2",
                        "oss.s3.endpoint=https://example.r2.cloudflarestorage.com",
                        "oss.s3.access-key=test",
                        "oss.s3.secret-key=test",
                        "oss.s3.bucket-name=assets",
                        "oss.s3.buckets.release-notes=docs",
                        "oss.s3.buckets.screenshots=docs",
                        "oss.s3.buckets.unused=",
                        "oss.s3.public-domain=https://cdn.example.com",
                        "oss.s3.base-path=dev"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(MultipartUploadService.class);
                    final var properties = context.getBean(OssProperties.class);
                    assertThat(properties.getStorageType()).isEqualTo(StorageType.fromValue("r2"));
                    assertThat(properties.getRegion()).isEqualTo("auto");
                    assertThat(properties.isPathStyleAccess()).isTrue();
                    assertThat(properties.isChunkedEncodingEnabled()).isFalse();
                    assertThat(properties.isAutoCreateBucket()).isFalse();
                    final var template = (RefreshableOssTemplate) context.getBean(OssTemplate.class);
                    final var s3 = (S3OssTemplate) template.getDelegate();
                    final var config = s3.getS3Client().serviceClientConfiguration();
                    assertThat(config.requestChecksumCalculation()).isEqualTo(RequestChecksumCalculation.WHEN_REQUIRED);
                    final URI url = URI.create(template.presignedGetUrl("photo 1.jpg", 600));
                    assertThat(url.getHost()).isEqualTo("example.r2.cloudflarestorage.com");
                    assertThat(url.getRawPath()).isEqualTo("/assets/dev/photo%201.jpg");
                    assertThat(url.getQuery()).contains("/auto/s3/aws4_request", "X-Amz-Signature=", "X-Amz-Expires=600");
                    final var docs = template.bucket("release-notes");
                    assertThat(docs.getBucketName()).isEqualTo("docs");
                    assertThat(template.bucket("screenshots").getBucketName()).isEqualTo("docs");
                    assertThat(template.bucket("unknown").getBucketName()).isEqualTo("assets");
                    assertThat(template.bucket("unused").getBucketName()).isEqualTo("assets");
                    assertThat(docs.presignedGetUrl("preview.png", 60).get()).contains("/docs/dev/preview.png?");
                });
    }

    @Test
    void explicitS3SettingsOverrideProviderDefaults() {
        final var source = new MapConfigurationPropertySource(Map.of(
                "oss.s3.storage-type", "cloudflare-r2",
                "oss.s3.region", "us-east-1",
                "oss.s3.auto-create-bucket", "true",
                "oss.s3.path-style-access", "false",
                "oss.s3.chunked-encoding-enabled", "true"
        ));
        final var properties = new Binder(source).bind("oss.s3", OssProperties.class).get();
        assertThat(properties.getStorageType()).isEqualTo(StorageType.CLOUDFLARE_R2);
        assertThat(properties.getRegion()).isEqualTo("us-east-1");
        assertThat(properties.isAutoCreateBucket()).isTrue();
        assertThat(properties.isPathStyleAccess()).isFalse();
        assertThat(properties.isChunkedEncodingEnabled()).isTrue();
    }

    @Test
    void preservesDefaultsForMinioAndOtherS3Providers() {
        final var properties = new OssProperties();
        assertThat(properties.isPathStyleAccess()).isTrue();
        assertThat(properties.isChunkedEncodingEnabled()).isTrue();
        assertThat(properties.isAutoCreateBucket()).isTrue();
        properties.setStorageType(StorageType.AWS_S3);
        assertThat(properties.isPathStyleAccess()).isFalse();
        assertThat(properties.getRegion()).isEqualTo("us-east-1");
        assertThat(properties.isChunkedEncodingEnabled()).isTrue();
        assertThat(properties.isAutoCreateBucket()).isTrue();
        properties.setChunkedEncodingEnabled(false);
        assertThat(properties.isChunkedEncodingEnabled()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"cdn.example.com", "file:///tmp", "https://cdn.example.com?a=b",
            "https://cdn.example.com#fragment", "https://user@cdn.example.com"})
    void rejectsInvalidPublicDomainsAtConfigurationTime(String address) {
        assertThatIllegalArgumentException().isThrownBy(() -> new OssProperties().setPublicDomain(address))
                .withMessageContaining("oss.s3.public-domain");
    }

    @Test
    void registersSynchronousClientAndMultipartServiceWithoutContactingStorage() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        OssCoreAutoConfiguration.class, OssConfigRefreshAutoConfiguration.class
                ))
                .withPropertyValues(
                        "oss.s3.enabled=true",
                        "oss.s3.storage-type=minio",
                        "oss.s3.endpoint=http://127.0.0.1:1",
                        "oss.s3.access-key=test", "oss.s3.secret-key=test",
                        "oss.s3.bucket-name=test",
                        "oss.s3.auto-create-bucket=false"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(OssConnectionManager.class)
                            .hasSingleBean(MultipartUploadService.class)
                            .hasSingleBean(UploadController.class)
                            .hasSingleBean(OssTemplate.class);
                    final var template = (RefreshableOssTemplate) context.getBean(OssTemplate.class);
                    final var before = template.getDelegate();
                    context.publishEvent(new EnvironmentChangeEvent(Set.of("oss.s3.endpoint")));
                    assertThat(template.getDelegate()).isNotSameAs(before);
                });
    }

    @Test
    void localModeDoesNotCreateS3Beans(@TempDir Path path) {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(OssCoreAutoConfiguration.class))
                .withPropertyValues("oss.s3.enabled=true", "oss.s3.storageType=file", "oss.s3.endpoint=" + path.toUri())
                .run(context -> assertThat(context)
                        .hasSingleBean(OssTemplate.class)
                        .doesNotHaveBean(OssConnectionManager.class)
                        .doesNotHaveBean(MultipartUploadService.class));
    }
}
