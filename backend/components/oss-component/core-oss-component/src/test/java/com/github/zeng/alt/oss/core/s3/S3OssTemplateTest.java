package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.OssProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * S3OssTemplate 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class S3OssTemplateTest {
    @Test
    void acceptsStreamOfUnknownLengthAndKeepsBucketMetadata() throws Exception {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setBucketName("main");
        properties.setBasePath("base");
        final var template = new S3OssTemplate(s3, mock(S3Presigner.class), properties);
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().eTag("tag").build());
        final byte[] bytes = {1, 2, 3};
        final var file = template.upload("documents", new ByteArrayInputStream(bytes), "file.pdf");
        final var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        final var body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3).putObject(request.capture(), body.capture());
        assertThat(request.getValue().bucket()).isEqualTo("documents");
        assertThat(request.getValue().key()).isEqualTo("base/file.pdf");
        assertThat(file.getFileName()).isEqualTo("file.pdf");
        try (var stream = body.getValue().contentStreamProvider().newStream()) {
            assertThat(stream.readAllBytes()).containsExactly(bytes);
        }
    }
}
