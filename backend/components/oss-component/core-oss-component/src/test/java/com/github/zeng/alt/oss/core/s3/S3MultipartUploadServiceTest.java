package com.github.zeng.alt.oss.core.s3;

import com.github.zeng.alt.oss.MultipartUploadService;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.UploadPartInfo;
import com.github.zeng.alt.oss.core.upload.UploadController;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.ListMultipartUploadsRequest;
import software.amazon.awssdk.services.s3.model.ListMultipartUploadsResponse;
import software.amazon.awssdk.services.s3.model.ListPartsRequest;
import software.amazon.awssdk.services.s3.model.ListPartsResponse;
import software.amazon.awssdk.services.s3.model.MultipartUpload;
import software.amazon.awssdk.services.s3.model.Part;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * S3MultipartUploadService 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class S3MultipartUploadServiceTest {
    @Test
    void completionUsesOriginalBucketAndKeyEvenIfCallerSuppliesAnotherName() {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setBucketName("main");
        properties.setBasePath("prefix");
        properties.setPublicDomain("https://cdn.example.com");
        final var service = new S3MultipartUploadService(s3, properties);
        when(s3.listMultipartUploads(any(ListMultipartUploadsRequest.class))).thenReturn(
                ListMultipartUploadsResponse.builder()
                        .uploads(MultipartUpload.builder().uploadId("session").key("prefix/original.pdf").build())
                        .build());
        when(s3.completeMultipartUpload(any(CompleteMultipartUploadRequest.class)))
                .thenReturn(CompleteMultipartUploadResponse.builder().eTag("etag").build());
        final var file = service.completeUpload("session", "other", "renamed.pdf",
                List.of(new UploadPartInfo("session", 1, "first", 4L)));
        final var completion = ArgumentCaptor.forClass(CompleteMultipartUploadRequest.class);
        verify(s3).completeMultipartUpload(completion.capture());
        assertThat(completion.getValue().bucket()).isEqualTo("main");
        assertThat(completion.getValue().key()).isEqualTo("prefix/original.pdf");
        assertThat(file.getFileName()).isEqualTo("original.pdf");
        assertThat(file.getUrl()).isEqualTo("https://cdn.example.com/prefix/original.pdf");
    }

    @Test
    void emptyCompletionBodyFindsSessionKeyAndUploadedParts() {
        final var s3 = mock(S3Client.class);
        final var properties = new OssProperties();
        properties.setBucketName("main");
        final var controller = new UploadController(new S3MultipartUploadService(s3, properties), properties);
        when(s3.listMultipartUploads(any(ListMultipartUploadsRequest.class))).thenReturn(
                ListMultipartUploadsResponse.builder()
                        .uploads(MultipartUpload.builder().uploadId("id").key("original.pdf").build())
                        .build());
        when(s3.listParts(any(ListPartsRequest.class))).thenReturn(ListPartsResponse.builder()
                .parts(Part.builder().partNumber(1).eTag("first").size(4L).build()).build());
        when(s3.completeMultipartUpload(any(CompleteMultipartUploadRequest.class)))
                .thenReturn(CompleteMultipartUploadResponse.builder().eTag("etag").build());
        final var file = controller.completeUpload("id", null).getData();
        assertThat(file.getFileName()).isEqualTo("original.pdf");
        assertThat(file.getSize()).isEqualTo(4L);
        verify(s3).listMultipartUploads(any(ListMultipartUploadsRequest.class));
    }

    @Test
    void acceptsUnknownTotalSizeAndAdvertisesConfiguredPartSize() {
        final var service = mock(MultipartUploadService.class);
        final var properties = new OssProperties();
        properties.setMultipartPartSize(8388608);
        final var request = new UploadController.InitiateUploadRequest();
        request.setFileName("recording.mp4");
        when(service.initiateUpload("recording.mp4", null, null)).thenReturn("session");
        final var response = new UploadController(service, properties).initiateUpload(request);
        assertThat(response.getData()).containsEntry("uploadId", "session").containsEntry("partSize", 8388608);
    }
}
