package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 数据库选择和独立主密钥的凭据持久化。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantConnectionTemplateTest {
    @TempDir
    Path directory;

    @Test
    void encryptsCredentialsAndCanReadThemAfterRestart() {
        final Path key = directory.resolve("datasource.key");
        final var first = new TenantCredentialTemplate(key);
        final String encrypted = first.encrypt("secret-value");
        assertThat(encrypted).doesNotContain("secret-value");
        assertThat(new TenantCredentialTemplate(key).decrypt(encrypted)).isEqualTo("secret-value");
        assertThat(first.decrypt(first.encrypt(""))).isEmpty();
    }

    @Test
    void replacesOnlyPostgresDatabaseAndPreservesConnectionOptions() {
        final var original = new TenantConnectionDto(
                "jdbc:postgresql://127.0.0.1:5432/postgres?sslmode=require", "user", "secret", "org.postgresql.Driver"
        );
        final var selected = TenantJdbcHelper.getConnection(original, "business");
        assertThat(selected.url()).isEqualTo("jdbc:postgresql://127.0.0.1:5432/business?sslmode=require");
        assertThat(selected.password()).isEqualTo("secret");
        assertThat(selected.toString()).doesNotContain("secret");
    }

    @Test
    void listsTheCurrentH2CatalogAndDoesNotCreateAnUnselectedDatabase() {
        final var connection = new TenantConnectionDto(
                "jdbc:h2:mem:selection_test;DB_CLOSE_DELAY=-1", "sa", "", "org.h2.Driver"
        );
        assertThat(TenantJdbcHelper.listDatabases(connection).get()).containsExactly("SELECTION_TEST");
        assertThat(TenantJdbcHelper.getConnection(connection, "SELECTION_TEST").url()).isEqualTo(connection.url());
    }
}
