package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.StorageType;
import com.github.zeng.alt.oss.core.RefreshableOssTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.FileSystemResource;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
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
    void usesTheSamePublicUrlForUploadsMetadataAndListingsWithoutChangingTheObjectKey() {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setStorageType(StorageType.CLOUDFLARE_R2);
        properties.setBucketName("assets");
        properties.setBasePath("dev/");
        properties.setEndpoint("https://example.r2.cloudflarestorage.com/");
        properties.setPublicDomain("https://cdn.example.com/");
        properties.setBuckets(Map.of("receipts", "archive"));
        final var template = new S3OssTemplate(s3, mock(), properties);
        final String name = "docs/图 1+#?%.png";
        final String url = "https://cdn.example.com/dev/docs/%E5%9B%BE%201%2B%23%3F%25.png";
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        when(s3.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(1L).build());
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder()
                .contents(S3Object.builder().key("dev/" + name).size(1L).build())
                .isTruncated(false).build());

        assertThat(template.upload(new byte[]{1}, name).getUrl()).isEqualTo(url);
        final var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().key()).isEqualTo("dev/" + name);
        assertThat(template.getUrl(name)).isEqualTo(url);
        assertThat(template.getFileInfo(name).getUrl()).isEqualTo(url);
        assertThat(template.listFiles("docs/")).singleElement().satisfies(file -> {
            assertThat(file.getFileName()).isEqualTo(name);
            assertThat(file.getUrl()).isEqualTo(url);
        });
        assertThat(template.getUrl("archive", "a.pdf"))
                .isEqualTo("https://example.r2.cloudflarestorage.com/archive/dev/a.pdf");
        assertThat(template.bucket("receipts").getUrl("a.pdf").get())
                .isEqualTo("https://example.r2.cloudflarestorage.com/archive/dev/a.pdf");
    }

    @Test
    void fallsBackToTheConfiguredEndpointWithoutAPublicDomain() {
        final var properties = new OssProperties();
        properties.setBucketName("assets");
        properties.setEndpoint("https://s3.example.com/");
        properties.setPublicDomain(" ");
        final var template = new S3OssTemplate(mock(), mock(), properties);
        assertThat(template.getUrl("a.pdf")).isEqualTo("https://s3.example.com/assets/a.pdf");
        properties.setStorageType(StorageType.AWS_S3);
        assertThat(template.getUrl("a.pdf")).isEqualTo("https://assets.s3.example.com/a.pdf");
    }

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

    @Test
    void movesAcrossBucketsAndDeletesOnlyTheSourceKey() {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setBucketName("main");
        properties.setBasePath("base");
        final var template = new S3OssTemplate(s3, mock(), properties);
        template.move("docs", "a.pdf", "archive", "b.pdf");
        final var copy = ArgumentCaptor.forClass(CopyObjectRequest.class);
        final var delete = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        final var order = inOrder(s3);
        order.verify(s3).copyObject(copy.capture());
        order.verify(s3).deleteObject(delete.capture());
        assertThat(copy.getValue().sourceBucket()).isEqualTo("docs");
        assertThat(copy.getValue().sourceKey()).isEqualTo("base/a.pdf");
        assertThat(copy.getValue().destinationBucket()).isEqualTo("archive");
        assertThat(copy.getValue().destinationKey()).isEqualTo("base/b.pdf");
        assertThat(delete.getValue().bucket()).isEqualTo("docs");
        assertThat(delete.getValue().key()).isEqualTo("base/a.pdf");
    }

    @Test
    void usesRepeatableFileBodiesWithTheActualSize(@TempDir Path dir) throws Exception {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setBucketName("main");
        final var template = new RefreshableOssTemplate(new S3OssTemplate(s3, mock(), properties));
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().eTag("ok").build());
        final var file = Files.writeString(dir.resolve("test.txt"), "abc");
        final var uploaded = template.uploadResource("docs", new FileSystemResource(file), "a.txt", "text/plain");
        assertThat(uploaded.getBucketName()).isEqualTo("docs");
        assertThat(uploaded.getSize()).isEqualTo(3L);
        assertThat(uploaded.getContentType()).isEqualTo("text/plain");
        assertThat(template.upload(file.toFile(), "b.txt").getSize()).isEqualTo(3L);
    }
}
