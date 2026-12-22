package com.github.zeng.alt.oss.core.upload;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 上传资源的缓存边界和临时文件生命周期。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UploadSourceHelperTest {

    @Test
    void spillsLargeStreamsToDiskAndRemovesTheFileAfterUse() throws IOException {
        final var bytes = new byte[2 * 1024 * 1024];
        bytes[bytes.length - 1] = 12;
        final var input = new ByteArrayInputStream(bytes) {
            @Override
            public byte[] readAllBytes() {
                throw new AssertionError("should stream input");
            }
        };
        final Path temporary;
        try (var source = UploadSourceHelper.from(input)) {
            temporary = source.resource().getFile().toPath();
            assertThat(temporary).exists();
            assertThat(source.resource().contentLength()).isEqualTo(bytes.length);
            try (var replay = source.resource().getInputStream()) {
                assertThat(replay.readAllBytes()).isEqualTo(bytes);
            }
        }
        assertThat(temporary).doesNotExist();
    }

    @Test
    void keepsSmallInputsInMemory() throws IOException {
        try (var source = UploadSourceHelper.from(new ByteArrayInputStream(new byte[]{1, 2}))) {
            assertThat(source.resource().isFile()).isFalse();
            assertThat(source.resource().getContentAsByteArray()).containsExactly(1, 2);
        }
    }
}
