package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.annotation.DataPermission;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.access.AccessDeniedException;

import java.util.stream.BaseStream;

/**
 * 在有界读事务中启用权限快照；分页内容和 count 共享一次授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataPermissionMethodInterceptor implements MethodInterceptor {
    private final DataPermissionJpaTemplate template;

    DataPermissionMethodInterceptor(DataPermissionJpaTemplate template) {
        this.template = template;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        final Class<?> target = invocation.getThis().getClass();
        final DataPermission annotation = DataPermissionMethodHelper.resolve(invocation.getMethod(), target).get();
        if (BaseStream.class.isAssignableFrom(invocation.getMethod().getReturnType())) {
            throw new IllegalArgumentException("Permission-scoped streams must be consumed inside the method");
        }
        final var mapping = template.requireMapping(annotation.resource());
        try {
            return template.execute(mapping, () -> proceed(invocation)).getOrElseThrow(AccessDeniedException::new);
        } catch (InvocationFailure failure) {
            throw failure.getCause();
        }
    }

    private Object proceed(MethodInvocation invocation) {
        try {
            final Object returned = invocation.proceed();
            if (returned instanceof BaseStream<?, ?> stream) {
                stream.close();
                throw new IllegalArgumentException("Permission-scoped streams must be consumed inside the method");
            }
            return returned;
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new InvocationFailure(failure);
        }
    }

    private static final class InvocationFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;
        InvocationFailure(Throwable cause) { super(cause); }
    }
}
