package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.UserAvatarTemplate;
import com.github.zeng.alt.admin.infrastructure.repository.UserQueryMapperImpl;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.oss.OssFileInfo;
import com.github.zeng.alt.oss.OssProperties;
import com.github.zeng.alt.oss.OssTemplate;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 头像只允许本人替换，私有桶签名只出现在读取结果中。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserAvatarServiceTest {
    private final OssTemplate oss = mock();
    private final UserCommandHandler commands = mock();
    private final UserRepository users = mock();
    private final StaticListableBeanFactory beans = new StaticListableBeanFactory();
    private final UserAvatarTemplate avatars = new UserAvatarTemplate(
            beans.getBeanProvider(OssTemplate.class), beans.getBeanProvider(OssProperties.class)
    );
    private final UserServiceImpl service = new UserServiceImpl(users, mock(), mock(), avatars, commands);
    private static final String PREVIOUS = "avatars/7/8b9dff30-d5fa-43ca-9e54-825804336904.png";

    @BeforeEach
    void signIn() {
        final var user = SecurityUser.builder().id("7").username("alice").tenant("demo").build();
        TenantContextHolder.setTenantId("demo");
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }

    @AfterEach
    void signOut() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    private OssProperties enableStorage() {
        final var properties = new OssProperties();
        properties.setBucketName("private");
        beans.addBean("oss", oss);
        beans.addBean("ossProperties", properties);
        when(oss.bucket(anyString())).thenCallRealMethod();
        when(oss.resolveBucketName("avatar")).thenAnswer(call -> properties.findBucket("avatar").getOrElse("private"));
        when(oss.upload(anyString(), any(byte[].class), anyString(), eq("image/png"))).thenAnswer(call -> {
            final var uploaded = new OssFileInfo();
            uploaded.setBucketName(call.getArgument(0));
            return uploaded;
        });
        when(oss.presignedGetUrl(eq("private"), anyString(), eq(600))).thenReturn("https://signed/new");
        return properties;
    }

    @Test
    void keepsOldAvatarsInTheirOriginalBucketWhenTheMappingChanges() throws Exception {
        final var properties = enableStorage();
        properties.setBuckets(Map.of("avatar", "profile-images", "other", "documents"));
        when(oss.presignedGetUrl(eq("profile-images"), anyString(), eq(600))).thenReturn("https://signed/avatar");
        when(commands.replaceAvatar(eq(7L), anyString())).thenReturn(Option.some(PREVIOUS));
        assertThat(avatars.url(PREVIOUS)).isEqualTo("https://signed/new");
        assertThat(service.updateAvatar(image()).get()).isEqualTo("https://signed/avatar");
        final var key = ArgumentCaptor.forClass(String.class);
        verify(oss).upload(eq("profile-images"), any(byte[].class), key.capture(), eq("image/png"));
        verify(oss).delete("private", PREVIOUS);
        final String reference = "oss://profile-images/" + key.getValue();
        verify(commands).replaceAvatar(7L, reference);
        properties.setBuckets(Map.of());
        assertThat(avatars.url(reference)).isEqualTo("https://signed/avatar");
        avatars.delete(7L, reference);
        verify(oss).delete("profile-images", key.getValue());
    }

    @Test
    void neverDeletesExternalLinksOrAnotherUsersAvatar() {
        enableStorage();
        avatars.delete(8L, "oss://people/" + PREVIOUS);
        avatars.delete(7L, "https://example.com/" + PREVIOUS);
        verifyNoInteractions(oss);
    }

    @Test
    void replacesOnlyOwnAvatarAndRemovesPreviousObjectAfterSave() throws Exception {
        enableStorage();
        when(commands.replaceAvatar(eq(7L), anyString())).thenReturn(Option.some(PREVIOUS));
        assertThat(service.updateAvatar(image()).get()).isEqualTo("https://signed/new");
        final var key = ArgumentCaptor.forClass(String.class);
        final var bytes = ArgumentCaptor.forClass(byte[].class);
        final var order = inOrder(oss, commands);
        order.verify(oss).upload(eq("private"), bytes.capture(), key.capture(), eq("image/png"));
        assertThat(key.getValue()).matches("avatars/7/[a-f0-9-]{36}\\.png");
        order.verify(commands).replaceAvatar(7L, key.getValue());
        order.verify(oss).delete("private", PREVIOUS);
        final var decoded = ImageIO.read(new ByteArrayInputStream(bytes.getValue()));
        assertThat(decoded.getWidth()).isEqualTo(256);
        assertThat(decoded.getHeight()).isEqualTo(256);
    }

    @ParameterizedTest
    @ValueSource(strings = {"private", "people"})
    void onlyDeletesTheNewFileWhenSavingFails(String bucket) throws Exception {
        enableStorage().setBuckets(Map.of("avatar", bucket));
        when(commands.replaceAvatar(eq(7L), anyString())).thenThrow(new IllegalStateException("save failed"));
        assertThatThrownBy(() -> service.updateAvatar(image())).isInstanceOf(IllegalStateException.class);
        final var key = ArgumentCaptor.forClass(String.class);
        verify(oss).upload(eq(bucket), any(byte[].class), key.capture(), eq("image/png"));
        verify(oss).delete(bucket, key.getValue());
        verify(oss, never()).delete(anyString(), eq(PREVIOUS));
    }

    @Test
    void rejectsInvalidImagesAndCrossTenantWritesBeforeStorage() throws Exception {
        enableStorage();
        assertThat(service.updateAvatar(new MockMultipartFile("file", "fake.png", "image/png", new byte[]{1})).isLeft())
                .isTrue();
        assertThat(service.updateAvatar(image("gif", 40, 40)).isLeft()).isTrue();
        assertThat(service.updateAvatar(image("png", 4097, 1)).isLeft()).isTrue();
        assertThat(service.updateAvatar(new MockMultipartFile("file", new byte[0])).isLeft()).isTrue();
        assertThat(service.updateAvatar(new MockMultipartFile("file", new byte[1048577])).isLeft()).isTrue();
        TenantContextHolder.setTenantId("other");
        assertThat(service.updateAvatar(image()).isLeft()).isTrue();
        UserContextHolder.clear();
        assertThat(service.updateAvatar(image()).isLeft()).isTrue();
        verifyNoInteractions(oss, commands);
    }

    @Test
    void disabledStorageStillDisplaysLegacyLinks() throws Exception {
        assertThat(service.updateAvatar(image()).isLeft()).isTrue();
        assertThat(avatars.url("https://example.com/avatar.png")).isEqualTo("https://example.com/avatar.png");
        verifyNoInteractions(oss, commands);
    }

    @Test
    void signsEachQueryProjectionWithoutMutatingTheUserOrSigningOtherFiles() {
        enableStorage();
        final var user = new User();
        user.setAvatar(PREVIOUS);
        final var mapper = new UserQueryMapperImpl(avatars);
        assertThat(mapper.toDto(user, List.of()).getAvatar()).isEqualTo("https://signed/new");
        assertThat(mapper.toDetailDto(user).avatar()).isEqualTo("https://signed/new");
        assertThat(mapper.toInfoDto(user).getAvatar()).isEqualTo("https://signed/new");
        assertThat(user.getAvatar()).isEqualTo(PREVIOUS);
        assertThat(avatars.url("attachments/other.pdf")).isEqualTo("attachments/other.pdf");
    }

    private MockMultipartFile image() throws Exception {
        return image("jpeg", 400, 300);
    }

    private MockMultipartFile image(String format, int width, int height) throws Exception {
        final var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, bytes);
        return new MockMultipartFile("file", "../../ignored.jpg", "image/jpeg", bytes.toByteArray());
    }
}
