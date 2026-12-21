package com.github.zeng.alt.domain.key;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;

import java.io.Serializable;

public class SnowflakeIdGenerator implements IdentifierGenerator {

    public static final String GENERATOR_PROPERTY = "alt.id.generator";
    // 独立启动 Hibernate 时也要让不同实体共享序列。
    private static final IdGenerator DEFAULT_GENERATOR = new IdGenerator();

    @Override
    public Serializable generate(SharedSessionContractImplementor session, Object object) {
        final Object configured = session.getFactory().getProperties().get(GENERATOR_PROPERTY);
        return (configured instanceof IdGenerator generator ? generator : DEFAULT_GENERATOR).nextId();
    }
}
