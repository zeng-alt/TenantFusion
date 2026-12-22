package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.OssTemplate;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Named;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通过 avatar 业务桶管理头像。只保留裁剪后的图片，每次更换都使用新的对象键。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@CommonsLog
@RequiredArgsConstructor
public class UserAvatarTemplate {
    private static final Pattern AVATAR = Pattern.compile(
            "(?:oss://(?<bucket>[\\w.-]+)/)?(?<key>avatars/(?<owner>[0-9]+)/[0-9a-f-]{36}\\.png)"
    );
    private static final int SIZE = 256;
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_DIMENSION = 4096;
    private final ObjectProvider<OssTemplate> templates;
    private final ObjectProvider<OssProperties> properties;

    /** 使用指定桶上传，避免通用文件去重导致头像与其他附件共用对象。 */
    public Either<String, String> upload(long userId, MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            return Either.left("请选择不超过 1 MB 的头像图片");
        }
        return storage().toEither("请先启用 S3 兼容的 OSS 对象存储").flatMap(config ->
                Try.of(() -> normalize(file)).getOrElse(Option.none())
                        .toEither("请使用有效的 JPG 或 PNG 图片，宽高不能超过 4096 像素")
                        .map(bytes -> store(userId, bytes, config)));
    }

    private String store(long userId, byte[] bytes, OssProperties config) {
        final String key = "avatars/" + userId + "/" + UUID.randomUUID() + ".png";
        final String bucket = templates.getObject().bucket("avatar")
                .upload(bytes, key, MediaType.IMAGE_PNG_VALUE).getBucketName();
        // 旧头像和默认桶沿用纯对象键。独立桶记录实际位置，避免修改映射后读错或删错桶。
        return bucket.equals(config.getBucketName()) ? key : "oss://" + bucket + "/" + key;
    }

    /** 旧资料中的外链原样返回，只对应用生成的头像键签名。 */
    @Named("avatarUrl")
    public @Nullable String url(@Nullable String avatar) {
        final var match = AVATAR.matcher(avatar == null ? "" : avatar);
        if (!match.matches()) {
            return avatar;
        }
        return storage().map(p -> templates.getObject().presignedGetUrl(
                        bucketName(match, p), match.group("key"), p.getPresignedUrlExpiration()))
                .getOrNull();
    }

    /** 清理失败时保留已提交的新头像，外部链接和其他用户的文件不参与清理。 */
    public void delete(long userId, String avatar) {
        final var match = AVATAR.matcher(avatar);
        if (!match.matches() || !match.group("owner").equals(Long.toString(userId))) {
            return;
        }
        Try.run(() -> templates.getObject().delete(bucketName(match, properties.getObject()), match.group("key")))
                .onFailure(error -> log.warn("头像文件清理失败", error));
    }

    private String bucketName(Matcher match, OssProperties config) {
        return Option.of(match.group("bucket")).getOrElse(config.getBucketName());
    }

    private Option<OssProperties> storage() {
        return Option.of(properties.getIfAvailable()).filter(p -> p.getStorageType().isS3Compatible());
    }

    private Option<byte[]> normalize(MultipartFile file) throws IOException {
        try (var stream = file.getInputStream(); var input = new MemoryCacheImageInputStream(stream)) {
            final var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return Option.none();
            }
            final var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                final String format = reader.getFormatName();
                if (!("JPEG".equalsIgnoreCase(format) || "PNG".equalsIgnoreCase(format))
                        || reader.getWidth(0) > MAX_DIMENSION || reader.getHeight(0) > MAX_DIMENSION) {
                    return Option.none();
                }
                return Option.some(crop(reader.read(0)));
            } finally {
                reader.dispose();
            }
        }
    }

    private byte[] crop(BufferedImage image) throws IOException {
        final int side = Math.min(image.getWidth(), image.getHeight());
        final int x = (image.getWidth() - side) / 2;
        final int y = (image.getHeight() - side) / 2;
        final var square = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        final var graphics = square.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(image, 0, 0, SIZE, SIZE, x, y, x + side, y + side, null);
        } finally {
            graphics.dispose();
        }
        final var output = new ByteArrayOutputStream();
        ImageIO.write(square, "png", output);
        return output.toByteArray();
    }
}
