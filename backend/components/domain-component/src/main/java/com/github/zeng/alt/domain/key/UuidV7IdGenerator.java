package com.github.zeng.alt.domain.key;

import org.hibernate.MappingException;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.generator.BeforeExecutionGenerator;
import org.hibernate.generator.EventType;
import org.hibernate.generator.EventTypeSets;
import org.hibernate.generator.GeneratorCreationContext;
import org.hibernate.id.uuid.UuidVersion7Strategy;
import org.hibernate.type.descriptor.java.UUIDJavaType;

import java.util.EnumSet;
import java.util.UUID;

/**
 * 使用 Hibernate 内置的 UUIDv7 策略生成主键，按实体声明的 Java 类型转换。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class UuidV7IdGenerator implements BeforeExecutionGenerator {

    private final Class<?> idType;

    public UuidV7IdGenerator(GeneratorCreationContext context) {
        idType = context.getType().getReturnedClass();
        if (idType != UUID.class && idType != String.class && idType != byte[].class) {
            throw new MappingException("@UuidV7Id 仅支持 UUID、String 或 byte[]，实际类型为 " + idType.getTypeName());
        }
    }

    @Override
    public EnumSet<EventType> getEventTypes() {
        return EventTypeSets.INSERT_ONLY;
    }

    @Override
    public Class<?> getGeneratedType() {
        return idType;
    }

    @Override
    public Object generate(
            SharedSessionContractImplementor session,
            Object owner,
            Object currentValue,
            EventType eventType
    ) {
        final UUID id = UuidVersion7Strategy.INSTANCE.generateUuid(session);
        return UUIDJavaType.INSTANCE.unwrap(id, idType, session);
    }
}
