package com.github.zeng.alt.oss.core;

import com.github.zeng.alt.oss.MultipartUploadService;
import com.github.zeng.alt.oss.OssConnectionManager;
import com.github.zeng.alt.oss.OssTemplate;
import com.github.zeng.alt.oss.core.config.OssConfigRefreshAutoConfiguration;
import com.github.zeng.alt.oss.core.upload.UploadController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;

import java.nio.file.Path;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OssCoreAutoConfiguration 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class OssCoreAutoConfigurationTest {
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
