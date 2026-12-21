package com.github.zeng.alt.rest.apt.generator;

import com.github.zeng.alt.rest.apt.meta.MethodMeta;
import com.github.zeng.alt.rest.apt.meta.RepositoryMeta;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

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
                .addEnabledMethod(MethodMeta.PATCH)
                .build();
        assertThat(HandlerGenerator.generate(meta, true, null).toString()).contains("request.body(ChangeCmd.class)");
        assertThat(PatchMapperGenerator.generate(meta, null).toString()).contains("patchMergeEntity(ChangeCmd dto");
    }
}
