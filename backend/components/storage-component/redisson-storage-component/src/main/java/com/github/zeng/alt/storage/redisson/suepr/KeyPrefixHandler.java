package com.github.zeng.alt.storage.redisson.suepr;

import com.github.zeng.alt.storage.DefaultKeyPrefixStrategy;
import com.github.zeng.alt.storage.KeyPrefixStrategy;
import org.redisson.config.NameMapper;

/**
 * redis缓存key前缀处理
 *
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年10月16日 16:41
 */
public class KeyPrefixHandler extends DefaultKeyPrefixStrategy implements NameMapper {

    private final KeyPrefixStrategy chain;

    public KeyPrefixHandler(String keyPrefix) {
        this(new DefaultKeyPrefixStrategy(keyPrefix));
    }

    private KeyPrefixHandler(KeyPrefixStrategy chain) {
        super("");
        this.chain = chain;
    }

    @Override
    public String map(String name) {
        return chain.map(name);
    }

    @Override
    public String unmap(String name) {
        return chain.unmap(name);
    }

    @Override
    public KeyPrefixHandler andThen(KeyPrefixStrategy next) {
        return new KeyPrefixHandler(chain.andThen(next));
    }
}
