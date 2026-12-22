package com.github.zeng.alt.oss.core.upload;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 将一次性上传流转换为可重复读取的资源，供摘要计算、上传和缩略图共用。
 * 调用方负责关闭原始输入流。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class UploadSourceHelper implements Closeable {

    private static final int MEMORY_LIMIT = 1024 * 1024;
    private final Resource resource;

    private UploadSourceHelper(Resource resource) {
        this.resource = resource;
    }

    /** 小文件只保留在内存中，大文件由临时文件承载。 */
    public static UploadSourceHelper from(InputStream stream) throws IOException {
        final byte[] prefix = stream.readNBytes(MEMORY_LIMIT + 1);
        if (prefix.length <= MEMORY_LIMIT) {
            return new UploadSourceHelper(new ByteArrayResource(prefix));
        }
        final Path path = Files.createTempFile("oss-upload-", ".tmp");
        try (var output = Files.newOutputStream(path)) {
            output.write(prefix);
            stream.transferTo(output);
        } catch (IOException | RuntimeException error) {
            Files.deleteIfExists(path);
            throw error;
        }
        return new UploadSourceHelper(new FileSystemResource(path));
    }

    public Resource resource() {
        return resource;
    }

    @Override
    public void close() throws IOException {
        if (resource.isFile()) {
            Files.deleteIfExists(resource.getFile().toPath());
        }
    }
}
