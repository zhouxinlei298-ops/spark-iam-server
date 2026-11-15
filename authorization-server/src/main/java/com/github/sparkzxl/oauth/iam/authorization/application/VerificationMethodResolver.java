package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 解析策略配置与交互入参中的附加验证方法编码。
 * </p>
 *
 * <p>框架的 {@code VerificationMethod#of(String)} 只认识内建编码；一旦宿主注册自定义方法，
 * 所有“编码 → 方法”的解析点都必须走注册表，否则自定义编码会被判为不支持。本解析器统一该口径：
 * 先按本次部署已装配的方法解析（内建与宿主自定义编码走同一条路径），未装配 handler 的内建编码
 * 仍回退到框架内建声明，保持既有策略配置与冻结会话的兼容行为。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 17:40:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class VerificationMethodResolver {

    private final VerificationMethodRegistry registry;

    /**
     * 创建附加验证方法解析器。
     *
     * @param registry 附加验证方法注册表
     * @throws NullPointerException 注册表为空时抛出
     */
    public VerificationMethodResolver(VerificationMethodRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
    }

    /**
     * 解析附加验证方法编码，不抛异常。
     *
     * @param value 方法编码
     * @return 已装配的方法或内建方法声明；空值与未支持的编码返回 {@code null}
     */
    public VerificationMethod resolveOrNull(String value) {
        String code = StringUtils.trimToNull(value);
        if (code == null) {
            return null;
        }
        Optional<VerificationMethodHandler> registered = registry.findByCode(code);
        if (registered.isPresent()) {
            return registered.get().descriptor().method();
        }
        // 未装配 handler 的内建编码仍按内建声明解析：保持既有策略配置与历史数据的解析行为。
        return VerificationMethod.builtInOrNull(code.toUpperCase(Locale.ROOT));
    }

    /**
     * 解析附加验证方法编码。
     *
     * @param value 方法编码
     * @return 已装配的方法或内建方法声明
     * @throws IllegalArgumentException 编码为空或未支持时抛出
     */
    public VerificationMethod require(String value) {
        VerificationMethod method = resolveOrNull(value);
        if (method == null) {
            throw new IllegalArgumentException("verification method is not supported");
        }
        return method;
    }

    /**
     * 查找已装配的方法处理器。
     *
     * <p>只返回本次部署真正装配的 handler：需要读取方法能力描述器（例如是否支持重发）时使用，
     * 未装配的内建编码不会被回退解析。</p>
     *
     * @param value 方法编码
     * @return 方法处理器；编码为空或未装配时返回 {@code null}
     */
    public VerificationMethodHandler handlerOrNull(String value) {
        String code = StringUtils.trimToNull(value);
        return code == null ? null : registry.findByCode(code).orElse(null);
    }
}
