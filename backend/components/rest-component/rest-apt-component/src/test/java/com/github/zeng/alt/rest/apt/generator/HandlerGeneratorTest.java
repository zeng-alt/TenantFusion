package com.github.zeng.alt.rest.apt.generator;

import com.github.zeng.alt.rest.apt.meta.MethodMeta;
import com.github.zeng.alt.rest.apt.meta.RepositoryMeta;
import com.github.zeng.alt.rest.apt.processor.CrudRestProcessor;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * HandlerGenerator 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class HandlerGeneratorTest {
    @Test
    void usesUpdateTypeForBothPatchHandlerAndMapper() {
        final var update = ClassName.get("example", "ChangeCmd");
        final var meta = RepositoryMeta.builder()
                .repositorySimpleName("SampleRepository")
                .repositoryPackageName("example")
                .generatedPackageName("example")
                .entityType(ClassName.get("example", "Sample"))
                .idType(ClassName.get(Long.class))
                .updateType(update)
                .patchIgnore("code")
                .addEnabledMethod(MethodMeta.PATCH)
                .build();
        assertThat(HandlerGenerator.generate(meta, true, null).toString()).contains("request.body(ChangeCmd.class)");
        assertThat(PatchMapperGenerator.generate(meta, null).toString()).contains("patchMergeEntity(ChangeCmd dto", "target = \"code\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Long", "UUID", "String"})
    void compilesHandlersWithRepositoryIdType(String type, @TempDir Path dir) throws Exception {
        final var entity = Files.writeString(dir.resolve("Sample.java"), """
                package sample;
                import java.util.UUID;
                @jakarta.persistence.Entity
                public class Sample {
                    @jakarta.persistence.Id
                    @com.github.zeng.alt.domain.key.%2$s
                    private %1$s id;
                    public %1$s getId() { return id; }
                    public void setId(%1$s id) { this.id = id; }
                }
                """.formatted(type, type.equals("Long") ? "SnowflakeId" : "UuidV7Id"));
        final var repository = Files.writeString(dir.resolve("SampleRepository.java"), """
                package sample;
                import java.util.UUID;
                import com.github.zeng.alt.domain.base.BaseRepository;
                import com.github.zeng.alt.rest.annotation.CrudRest;
                @CrudRest(path = "/sample", update = true)
                public interface SampleRepository extends BaseRepository<Sample, %s> {}
                """.formatted(type));
        final var compiler = ToolProvider.getSystemJavaCompiler();
        final var diagnostics = new StringWriter();
        final var options = List.of("-d", dir.toString(), "-classpath",
                System.getProperty("crudRest.testClasspath", System.getProperty("java.class.path")));
        try (var files = compiler.getStandardFileManager(null, null, null)) {
            final var sources = files.getJavaFileObjects(entity, repository);
            final var task = compiler.getTask(diagnostics, files, null, options, null, sources);
            task.setProcessors(List.of(new CrudRestProcessor()));
            assertThat(task.call()).as(diagnostics.toString()).isTrue();
            assertThat(dir.resolve("sample/SampleHandler.class")).exists();
        }
    }
}
