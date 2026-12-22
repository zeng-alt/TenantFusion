package com.github.zeng.alt.domain.key;

import com.github.zeng.alt.domain.config.DomainAutoConfiguration;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.MappingException;
import org.hibernate.cfg.Configuration;
import org.hibernate.cfg.ManagedBeanSettings;
import org.hibernate.generator.GeneratorCreationContext;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.annotation.ReflectiveRuntimeHintsRegistrar;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.orm.jpa.hibernate.SpringBeanContainer;

import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 UUIDv7 主键的生成时机、映射类型与持久化结果。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UuidV7IdGeneratorTest {

    @Test
    void generatesDistinctVersion7IdsBeforeInsertAndKeepsThemOnUpdate() {
        try (var factory = configuration().addAnnotatedClass(Document.class).buildSessionFactory()) {
            factory.inTransaction(session -> {
                final long start = System.currentTimeMillis();
                final var documents = Stream.generate(Document::new).limit(100).toList();
                documents.forEach(session::persist);
                final long end = System.currentTimeMillis();
                assertThat(documents).extracting(document -> document.id)
                        .doesNotContainNull().doesNotHaveDuplicates()
                        .allSatisfy(id -> {
                            assertThat(id.version()).isEqualTo(7);
                            assertThat(id.variant()).isEqualTo(2);
                            assertThat(id.getMostSignificantBits() >>> 16).isBetween(start, end);
                        });
                final var first = documents.getFirst();
                final UUID original = first.id;
                session.flush();
                first.title = "edited";
                session.flush();
                session.clear();
                assertThat(session.find(Document.class, original).title).isEqualTo("edited");
            });
        }
    }

    @Test
    void supportsStringPropertiesAndBinaryFields() {
        final var configuration = configuration().addAnnotatedClass(Note.class).addAnnotatedClass(Attachment.class);
        final var container = new SpringBeanContainer(new DefaultListableBeanFactory());
        configuration.getProperties().put(ManagedBeanSettings.BEAN_CONTAINER, container);
        try (var factory = configuration.buildSessionFactory()) {
            factory.inTransaction(session -> {
                final var note = new Note();
                final var attachment = new Attachment();
                session.persist(note);
                session.persist(attachment);
                session.flush();
                session.clear();

                final String id = session.find(Note.class, note.getId()).getId();
                assertThat(id).hasSize(36);
                assertThat(UUID.fromString(id).version()).isEqualTo(7);
                final var bytes = session.find(Attachment.class, attachment.id).id;
                assertThat(bytes).hasSize(16);
                final var buffer = ByteBuffer.wrap(bytes);
                assertThat(new UUID(buffer.getLong(), buffer.getLong()).version()).isEqualTo(7);
            });
        }
    }

    @Test
    void rejectsUnsupportedIdTypesDuringMapping() {
        assertThatThrownBy(() -> configuration().addAnnotatedClass(InvalidId.class).buildSessionFactory().close())
                .rootCause().isInstanceOf(MappingException.class)
                .hasMessageContaining("@UuidV7Id").hasMessageContaining("java.lang.Long");
    }

    @Test
    void registersGeneratorConstructorForNativeImages() throws NoSuchMethodException {
        final var hints = new RuntimeHints();
        new ReflectiveRuntimeHintsRegistrar().registerRuntimeHints(hints, DomainAutoConfiguration.class);
        final var constructor = UuidV7IdGenerator.class.getConstructor(GeneratorCreationContext.class);
        assertThat(RuntimeHintsPredicates.reflection().onConstructorInvocation(constructor).test(hints)).isTrue();
    }

    private Configuration configuration() {
        return new Configuration()
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:uuid_v7")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
    }

    @Entity
    static class Document {
        @Id
        @UuidV7Id
        UUID id;

        String title;
    }

    @Entity
    static class Note {
        private String id;

        @Id
        @UuidV7Id
        @Column(length = 36)
        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }
    }

    @Entity
    static class Attachment {
        @Id
        @UuidV7Id
        @Column(length = 16)
        byte[] id;
    }

    @Entity
    static class InvalidId {
        @Id
        @UuidV7Id
        Long id;
    }
}
