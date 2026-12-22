package com.github.zeng.alt.oss.jpa.service;

import com.github.zeng.alt.oss.OssFileRecordService;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.ThumbnailProperties;
import com.github.zeng.alt.oss.core.DefaultThumbnailService;
import com.github.zeng.alt.oss.core.RefreshableOssTemplate;
import com.github.zeng.alt.oss.core.local.FileSystemOssTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证存储委派、上传源复用和按桶批量更新。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PersistingOssTemplateTest {

    private final OssFileRecordService records = mock();
    private final OssProperties properties = new OssProperties();
    private RefreshableOssTemplate storage;
    private PersistingOssTemplate template;

    @BeforeEach
    void setUp(@TempDir Path dir) {
        properties.setEndpoint(dir.toUri().toString());
        properties.setBucketName("main");
        storage = new RefreshableOssTemplate(new FileSystemOssTemplate(properties));
        final var thumbnails = new ThumbnailProperties();
        template = new PersistingOssTemplate(storage, records, () -> "u", null,
                new DefaultThumbnailService(thumbnails), thumbnails);
    }

    @ParameterizedTest
    @CsvSource({
            "gif,image/gif", "webp,image/webp", "bmp,image/bmp", "svg,image/svg+xml", "ico,image/x-icon",
            "docx,application/msword", "xlsx,application/vnd.ms-excel", "pptx,application/vnd.ms-powerpoint",
            "csv,text/csv", "zip,application/zip", "rar,application/vnd.rar", "tar,application/x-tar",
            "gz,application/gzip", "wav,audio/wav", "ogg,audio/ogg", "flac,audio/flac", "aac,audio/aac",
            "avi,video/x-msvideo", "mkv,video/x-matroska", "webm,video/webm", "mov,video/quicktime",
            "jpg,image/jpeg", "md,application/octet-stream", "mp3,audio/mpeg", "mp4,video/mp4"
    })
    void preservesDetectedTypesForReplayableContent(String extension, String mime) {
        assertThat(template.upload(new byte[0], "path/example." + extension).getContentType()).isEqualTo(mime);
    }

    @Test
    void readsTheOriginalFileAgainForThumbnailGeneration(@TempDir Path dir) throws IOException {
        final var file = dir.resolve("image.png").toFile();
        ImageIO.write(new BufferedImage(10, 8, BufferedImage.TYPE_INT_RGB), "png", file);
        final var image = template.upload(file, "image.png");
        assertThat(image.getSize()).isEqualTo(file.length());
        assertThat(storage.exists("thumbnails/image_thumb.png")).isTrue();
        assertThat(file).exists();
    }

    @Test
    void routesExplicitBusinessBucketsIndependentlyOfFileRecords() throws IOException {
        properties.setBuckets(Map.of("reports", "exported-files", "empty", "  "));
        final var reports = template.bucket("reports");
        final var fallback = template.bucket("unmapped");
        final String key = "2026/report.txt";
        assertThat(reports.upload(new byte[]{1}, key).getBucketName()).isEqualTo("exported-files");
        assertThat(fallback.upload(new ByteArrayInputStream(new byte[]{2}), key).getBucketName()).isEqualTo("main");
        assertThat(template.bucket("empty").getBucketName()).isEqualTo("main");
        assertThat(reports.getFileInfo(key).get().getBucketName()).isEqualTo("exported-files");
        try (final var stream = reports.download(key).get()) {
            assertThat(stream.readAllBytes()).containsExactly(1);
        }
        reports.delete(key);
        assertThat(reports.download(key).isEmpty()).isTrue();
        assertThat(reports.exists(key)).isFalse();
        assertThat(fallback.exists(key)).isTrue();
        verifyNoMoreInteractions(records);
    }

    @Test
    void reusesABusinessBucketAfterRefreshingTheStorageConnection(@TempDir Path dir) {
        final var exports = template.bucket("monthly-exports");
        assertThat(exports.upload(new byte[]{1}, "report.csv", "text/csv").getBucketName()).isEqualTo("main");
        final var replacement = new OssProperties();
        replacement.setEndpoint(dir.toUri().toString());
        replacement.setBuckets(Map.of("monthly-exports", "reports"));
        storage.swapDelegate(new FileSystemOssTemplate(replacement));

        assertThat(exports.exists("report.csv")).isFalse();
        final var stream = new ByteArrayInputStream(new byte[]{2});
        assertThat(exports.upload(stream, "report.csv", "text/csv").getBucketName()).isEqualTo("reports");
        assertThat(template.bucket("unmapped").getBucketName()).isEqualTo("default");
    }

    @Test
    void resolvesUntrackedSourcesAndExplicitBuckets() {
        storage.upload(new byte[]{1}, "old");
        template.copy("old", "new");
        template.move("old", "moved");
        assertThat(storage.exists("old")).isFalse();
        assertThat(storage.exists("new")).isTrue();
        template.copy("main", "moved", "archive", "copy");
        template.move("archive", "copy", "docs", "target");
        assertThat(storage.exists("archive", "copy")).isFalse();
        assertThat(storage.exists("docs", "target")).isTrue();
        verify(records).recordTransfer(eq("archive"), eq("copy"), any(), eq(true));
    }

    @Test
    void groupsDeletesAndWritesOneStatusUpdatePerBucket() {
        final var keys = List.of("one", "two", "three", "one");
        when(records.findBucketsByFileNames(keys)).thenReturn(Map.of("one", "docs", "two", "docs"));
        template.delete(keys);
        verify(records).findBucketsByFileNames(keys);
        verify(records).markDeletedByFileNames("docs", List.of("one", "two"));
        verify(records).markDeletedByFileNames("", List.of("three"));
        verifyNoMoreInteractions(records);
    }
}
