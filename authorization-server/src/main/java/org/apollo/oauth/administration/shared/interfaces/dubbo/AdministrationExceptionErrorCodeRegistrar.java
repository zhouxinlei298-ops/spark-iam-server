package org.apollo.oauth.administration.shared.interfaces.dubbo;

import com.github.sparkzxl.core.support.ExceptionCodeResolver;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apollo.integration.admin.api.shared.error.AdministrationException;
import org.apollo.integration.admin.api.shared.error.ConflictException;
import org.apollo.integration.admin.api.shared.error.ForbiddenException;
import org.apollo.integration.admin.api.shared.error.NotFoundException;
import org.apollo.integration.admin.api.shared.error.ProtocolException;
import org.apollo.integration.admin.api.shared.error.RateLimitedException;
import org.apollo.integration.admin.api.shared.error.ServerException;
import org.apollo.integration.admin.api.shared.error.TimeoutException;
import org.apollo.integration.admin.api.shared.error.TransportException;
import org.apollo.integration.admin.api.shared.error.UnauthenticatedException;
import org.apollo.integration.admin.api.shared.error.UnavailableException;

/**
 * <p>
 * 契约异常族的 Dubbo 错误码注册器
 * </p>
 * <p>
 * {@code ExceptionCodeResolver} 按精确类匹配，且框架默认只兜底 {@code C0110}；不注册时
 * {@code ADMN_401/403/404/409/429/503/504} 会在 Dubbo 线上被折叠成单一错误码，消费方无法按错误码
 * 做统一重试与冲突处理。注册器集中在这一点，把每个具体契约异常映射到它自身携带的稳定错误码
 * （{@link AdministrationException#errorCode()}），由守卫测试锁死"新增异常子类未注册即失败"。
 * </p>
 *
 * <p>本类属于 provider 侧传输错误翻译，落在 {@code shared/interfaces}；装配点见
 * {@code AdministrationExceptionErrorCodeConfiguration}。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public final class AdministrationExceptionErrorCodeRegistrar {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private static final Set<Class<? extends AdministrationException>> REGISTERED_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    UnauthenticatedException.class,
                    ForbiddenException.class,
                    NotFoundException.class,
                    ConflictException.class,
                    RateLimitedException.class,
                    TimeoutException.class,
                    UnavailableException.class,
                    ServerException.class,
                    ProtocolException.class,
                    TransportException.class)));

    private AdministrationExceptionErrorCodeRegistrar() {
    }

    /**
     * 为每个具体契约异常注册错误码解析器；重复调用无副作用。
     */
    public static void registerAll() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        for (Class<? extends AdministrationException> exceptionType : REGISTERED_TYPES) {
            ExceptionCodeResolver.registerResolver(exceptionType, exception ->
                    new ExceptionCodeResolver.ResolvedError(
                            ((AdministrationException) exception).errorCode(), exception.getMessage()));
        }
    }

    /**
     * 返回已注册的契约异常类型。
     *
     * @return 已注册的具体契约异常类型集合
     */
    public static Set<Class<? extends AdministrationException>> registeredTypes() {
        return REGISTERED_TYPES;
    }
}
