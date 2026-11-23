package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCredentialCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialUpdateCmd;
import com.github.zeng.alt.storage.CacheHashOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 统一服务凭据的登记、授权、轮换与停用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCredentialTemplateTest {
    @Test
    void onePlatformRecordIsVisibleToEveryReceiverAndRotationRevokesTheOldCredential() {
        final var values = new HashMap<String, Object>();
        final var hashes = mock(CacheHashOperations.class);
        when(hashes.get(anyString(), anyString())).thenAnswer(call -> values.get(call.getArgument(1)));
        when(hashes.entries(anyString())).thenAnswer(call -> Map.copyOf(values));
        doAnswer(call -> { values.put(call.getArgument(1), call.getArgument(2)); return null; })
                .when(hashes).put(anyString(), anyString(), any());
        final var storage = mock(StorageTemplate.class); when(storage.opsForHash()).thenReturn(hashes);
        final var platform = new StorageServiceCredentialTemplate(storage, JsonMapper.builder().build());
        final var receiver = new StorageServiceCredentialTemplate(storage, JsonMapper.builder().build());
        final var command = new ServiceCredentialCmd("workflow", Set.of("config:read"), Map.of("apps", Set.of("shop")));
        final var issued = platform.create(command).get();
        assertThat(values.values().toString()).doesNotContain(issued.credential());
        assertThat(issued.toString()).doesNotContain(issued.credential());
        assertThat(platform.create(command).isLeft()).isTrue();
        assertThat(receiver.getDetail("workflow").get().get().credentialHash())
                .isEqualTo(ServiceCredentialHelper.hash(issued.credential()));
        assertThat(receiver.list().get()).hasSize(1);
        final var replacement = platform.rotate("workflow").get();
        assertThat(replacement.credential()).isNotEqualTo(issued.credential());
        assertThat(receiver.getDetail("workflow").get().get().credentialHash())
                .isEqualTo(ServiceCredentialHelper.hash(replacement.credential()));
        platform.update("workflow", new ServiceCredentialUpdateCmd(false, Set.of("abac:read"), Map.of())).get();
        assertThat(receiver.getDetail("workflow").get().get().enabled()).isFalse();
        assertThat(receiver.getDetail("workflow").get().get().scopes()).containsExactly("abac:read");
    }
}
