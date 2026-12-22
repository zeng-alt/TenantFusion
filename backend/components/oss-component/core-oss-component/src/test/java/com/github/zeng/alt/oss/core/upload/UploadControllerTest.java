package com.github.zeng.alt.oss.core.upload;

import com.github.zeng.alt.oss.MultipartUploadService;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.UploadPartInfo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 二进制分片支持已知长度和分块传输。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UploadControllerTest {

    @ParameterizedTest
    @ValueSource(longs = {3, -1})
    void passesTheActualLengthAndContentToMultipartStorage(long length) throws IOException {
        final var service = mock(MultipartUploadService.class);
        final var controller = new UploadController(service, new OssProperties());
        final var input = new ByteArrayInputStream(new byte[]{1, 2, 3});
        when(service.uploadPart(eq("upload"), eq(1), eq(3L), any())).thenAnswer(call -> {
            final InputStream payload = call.getArgument(3);
            if (length >= 0) {
                assertThat(payload).isSameAs(input);
            }
            assertThat(payload.readAllBytes()).containsExactly(1, 2, 3);
            return new UploadPartInfo("upload", 1, "tag", 3L);
        });
        final var part = controller.uploadPartRaw("upload", 1, length, input);
        assertThat(part.getData().getEtag()).isEqualTo("tag");
    }
}
