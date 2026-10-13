package org.apollo.oauth.iam.authentication.infrastructure.flow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowReference;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.binding.FlowResolver;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.source.FlowDefaultsProviderFactory;
import com.github.sparkzxl.iam.server.event.AuthorizationServerCorrelation;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientFlowBinding;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationClientFlowBindingMapper;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditResult;
import org.apollo.oauth.administration.platform.application.service.FlowMetricsRecorder;
import org.apollo.oauth.administration.platform.application.service.FlowResolutionAuditRecorder;
import org.apollo.oauth.administration.platform.domain.repository.TenantFlowSelectionRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowSelection;

/**
 * V2 Flow 选择解析器。
 *
 * <p>按客户端覆盖 -> 租户选择 -> 平台默认 -> 内置基线优先级解析 Flow。
 * 关键规则：
 * <ul>
 *   <li>CUSTOM 缺失/禁用/无效时失败关闭，不回退默认</li>
 *   <li>只有平台默认权威返回 NOT_FOUND 时才进入代码内置安全基线</li>
 *   <li>UNAVAILABLE/DISABLED/INVALID 不允许降级</li>
 * </ul></p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
public class V2FlowSelectionResolver implements FlowResolver {

    private final VersionedFlowLoader catalog;
    private final TenantFlowSelectionRepository selectionRepository;
    private final ApplicationClientFlowBindingMapper bindingMapper;
    /**
     * 内置默认流程工厂的惰性来源：只在平台/租户定义缺失的兜底路径上才需要它。
     *
     * <p>启动期不强依赖该工厂，避免 {@code FlowDefaultsProviderFactory} 构造时探测全部 provider、
     * 进而与 {@code FlowTaskRegistry} 形成构造期 Bean 循环；首次兜底时解析，行为不变。</p>
     */
    private final java.util.function.Supplier<FlowDefaultsProviderFactory> defaultsFactorySupplier;
    private final FlowResolutionAuditRecorder auditRecorder;
    private final FlowMetricsRecorder metricsRecorder;

    /**
     * V2FlowSelectionResolver构造器。
     *
     * @param catalog             catalog参数
     * @param selectionRepository 选择Repository参数
     * @param bindingMapper       绑定Mapper参数
     * @param defaultsFactory     默认工厂参数
     * @param auditRecorder       审计Recorder参数
     * @param metricsRecorder     metricsRecorder参数
     */
    public V2FlowSelectionResolver(VersionedFlowLoader catalog,
                                   TenantFlowSelectionRepository selectionRepository,
                                   ApplicationClientFlowBindingMapper bindingMapper,
                                   FlowDefaultsProviderFactory defaultsFactory,
                                   FlowResolutionAuditRecorder auditRecorder,
                                   FlowMetricsRecorder metricsRecorder) {
        this(catalog, selectionRepository, bindingMapper, () -> defaultsFactory, auditRecorder, metricsRecorder);
    }

    /**
     * 使用惰性默认流程工厂来源构造解析器。
     *
     * @param catalog                 版本化流程目录
     * @param selectionRepository     租户流程选择仓储
     * @param bindingMapper           客户端流程绑定查询
     * @param defaultsFactorySupplier 默认流程工厂来源（首次兜底时调用，可为 null）
     * @param auditRecorder           解析审计记录器
     * @param metricsRecorder         解析指标记录器
     */
    public V2FlowSelectionResolver(VersionedFlowLoader catalog,
                                   TenantFlowSelectionRepository selectionRepository,
                                   ApplicationClientFlowBindingMapper bindingMapper,
                                   java.util.function.Supplier<FlowDefaultsProviderFactory> defaultsFactorySupplier,
                                   FlowResolutionAuditRecorder auditRecorder,
                                   FlowMetricsRecorder metricsRecorder) {
        this.catalog = catalog;
        this.selectionRepository = selectionRepository;
        this.bindingMapper = bindingMapper;
        this.defaultsFactorySupplier = defaultsFactorySupplier == null ? () -> null : defaultsFactorySupplier;
        this.auditRecorder = auditRecorder;
        this.metricsRecorder = metricsRecorder;
    }

    private FlowDefaultsProviderFactory defaultsFactory() {
        return defaultsFactorySupplier.get();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowDefinition resolve(String clientId, FlowType flowType) {
        return definitionOrNull(resolveWithResult(clientId, flowType));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult resolveWithResult(String clientId, FlowType flowType) {
        try {
            return doResolveWithResult(clientId, flowType);
        } catch (RuntimeException exception) {
            log.error("Flow resolution failed: client={}, flowType={}", clientId, flowType, exception);
            return FlowResolutionResult.unavailable(FlowSource.PLATFORM_DEFAULT,
                    flowType == null ? null : flowType.value(), exception.getClass().getSimpleName());
        }
    }

    private FlowResolutionResult doResolveWithResult(String clientId, FlowType flowType) {
        String tenantId = resolveTenantId(clientId);
        // 1. 客户端级覆盖
        if (clientId != null && !clientId.trim().isEmpty()) {
            ApplicationClientFlowBinding clientBinding = findClientBinding(tenantId, clientId, flowType.value());
            if (clientBinding != null) {
                String mode = clientBinding.getSelectionMode();
                if ("CUSTOM".equals(mode)) {
                    FlowResolutionResult result = catalog.loadTenantCustom(tenantId, clientBinding.getCustomFlowKey());
                    if (result.isResolved()) {
                        recordAudit(tenantId, clientId, flowType, result, null);
                        return result;
                    }
                    // CUSTOM 失败关闭
                    log.error("Client CUSTOM resolution failed (fail-closed): client={}, flowType={}, result={}",
                            clientId, flowType, result);
                    recordAudit(tenantId, clientId, flowType, result, "client CUSTOM fail-closed");
                    return result;
                }
                if ("INHERIT_DEFAULT".equals(mode)) {
                    return resolvePlatformDefaultWithResult(flowType, tenantId, clientId);
                }
                // INHERIT_TENANT -> 继续到租户级
            }
        }

        // 2. 租户级选择
        TenantFlowSelection tenantSelection = findTenantSelection(tenantId, flowType.value());
        if (tenantSelection != null && "CUSTOM".equals(tenantSelection.getSelectionMode())) {
            FlowResolutionResult result = catalog.loadTenantCustom(tenantId, tenantSelection.getCustomFlowKey());
            if (result.isResolved()) {
                recordAudit(tenantId, clientId, flowType, result, null);
                return result;
            }
            // CUSTOM 失败关闭
            log.error("Tenant CUSTOM resolution failed (fail-closed): tenant={}, flowType={}, result={}",
                    tenantId, flowType, result);
            recordAudit(tenantId, clientId, flowType, result, "tenant CUSTOM fail-closed");
            return result;
        }

        // 3. 平台默认（INHERIT_DEFAULT 或无选择记录）
        return resolvePlatformDefaultWithResult(flowType, tenantId, clientId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowDefinition resolveByKey(String clientId, String flowKey) {
        return definitionOrNull(resolveByKeyWithResult(clientId, flowKey));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult resolveByKeyWithResult(String clientId, String flowKey) {
        try {
            return doResolveByKeyWithResult(clientId, flowKey);
        } catch (RuntimeException exception) {
            log.error("Flow key resolution failed: client={}, flowKey={}", clientId, flowKey, exception);
            return FlowResolutionResult.unavailable(FlowSource.PLATFORM_DEFAULT,
                    flowKey, exception.getClass().getSimpleName());
        }
    }

    private FlowResolutionResult doResolveByKeyWithResult(String clientId, String flowKey) {
        String tenantId = resolveTenantId(clientId);
        // 按 flowKey 精确加载（用于 Resume）
        FlowResolutionResult platformResult = catalog.loadPlatformDefaultByKey(flowKey);
        if (platformResult.isResolved()) {
            recordAudit(tenantId, clientId, null, platformResult, null);
            return platformResult;
        }
        if (!(platformResult instanceof FlowResolutionResult.NotFound)) {
            recordAudit(tenantId, clientId, null, platformResult, "platform key resolution fail-closed");
            return platformResult;
        }
        // 尝试租户自定义
        if (tenantId != null) {
            FlowResolutionResult tenantResult = catalog.loadTenantCustom(tenantId, flowKey);
            if (tenantResult.isResolved()) {
                recordAudit(tenantId, clientId, null, tenantResult, null);
                return tenantResult;
            }
            if (!(tenantResult instanceof FlowResolutionResult.NotFound)) {
                recordAudit(tenantId, clientId, null, tenantResult, "tenant key resolution fail-closed");
                return tenantResult;
            }
        }
        // 回退内置
        if (metricsRecorder != null) {
            metricsRecorder.recordBuiltinFallback(flowKey != null ? flowKey : "unknown", "resolveByKey NOT_FOUND");
        }
        FlowDefaultsProviderFactory defaultsFactory = defaultsFactory();
        FlowDefinition builtIn = defaultsFactory != null ? defaultsFactory.defaultFlow(null) : null;
        if (builtIn != null) {
            return FlowResolutionResult.resolved(FlowSource.BUILT_IN, builtIn.flowKey(), 0, null, builtIn);
        }
        return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowDefinition resolveByVersion(String flowBindingKey, FlowReference reference) {
        return definitionOrNull(resolveByVersionWithResult(flowBindingKey, reference));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult resolveByVersionWithResult(String flowBindingKey, FlowReference reference) {
        try {
            return doResolveByVersionWithResult(flowBindingKey, reference);
        } catch (RuntimeException exception) {
            FlowSource source = reference == null ? FlowSource.PLATFORM_DEFAULT : reference.source();
            String flowKey = reference == null ? null : reference.flowKey();
            log.error("Version-pinned Flow resolution failed: reference={}", reference, exception);
            return FlowResolutionResult.unavailable(source, flowKey, exception.getClass().getSimpleName());
        }
    }

    private FlowResolutionResult doResolveByVersionWithResult(String flowBindingKey, FlowReference reference) {
        if (reference == null) {
            return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, null);
        }
        String tenantId = resolveTenantId(flowBindingKey);
        String clientId = flowBindingKey;
        FlowResolutionResult result = catalog.loadByVersion(reference.source(),
                reference.flowKey(), reference.version());
        if (result.isResolved()) {
            if (reference.definitionHash() != null
                    && !Objects.equals(reference.definitionHash(),
                    ((FlowResolutionResult.Resolved) result).definitionHash())) {
                FlowResolutionResult mismatch = FlowResolutionResult.definitionHashMismatch(
                        reference.source(), reference.flowKey(), reference.version());
                recordAudit(tenantId, clientId, null, mismatch, "version-pinned resume failed");
                return mismatch;
            }
            if (metricsRecorder != null) {
                metricsRecorder.recordSessionResume(
                        reference.source() != null ? reference.source().value() : "UNKNOWN", "RESOLVED");
            }
            recordAudit(tenantId, clientId, null, result, "version-pinned resume");
            return result;
        }
        log.error("Version-pinned resolution failed: reference={}, result={}", reference, result);
        if (metricsRecorder != null) {
            metricsRecorder.recordSessionResume(
                    reference.source() != null ? reference.source().value() : "UNKNOWN",
                    result instanceof FlowResolutionResult.NotFound ? "NOT_FOUND" : "FAILED");
        }
        recordAudit(tenantId, clientId, null, result, "version-pinned resume failed");
        return result;
    }

    // ==================== 内部实现 ====================

    private FlowResolutionResult resolvePlatformDefaultWithResult(FlowType flowType, String tenantId, String clientId) {
        FlowResolutionResult result = catalog.loadPlatformDefault(flowType);
        if (result.isResolved()) {
            recordAudit(tenantId, clientId, flowType, result, null);
            return result;
        }
        FlowDefaultsProviderFactory defaultsFactory = defaultsFactory();
        // 只有 NOT_FOUND 才尝试内置基线
        if (result instanceof FlowResolutionResult.NotFound && defaultsFactory != null) {
            log.warn("Platform default NOT_FOUND, trying built-in baseline: flowType={}", flowType);
            recordAudit(tenantId, clientId, flowType, result, "fallback to built-in baseline");
            FlowDefinition builtIn = defaultsFactory.defaultFlow(flowType);
            if (builtIn != null) {
                if (metricsRecorder != null) {
                    metricsRecorder.recordBuiltinFallback(flowType.value(), "platform NOT_FOUND");
                }
                recordBuiltInResolution(tenantId, clientId, flowType, builtIn,
                        "platform default NOT_FOUND fallback");
                return FlowResolutionResult.resolved(FlowSource.BUILT_IN, builtIn.flowKey(), 0, null, builtIn);
            }
        }
        if (metricsRecorder != null && defaultsFactory == null
                && result instanceof FlowResolutionResult.NotFound) {
            metricsRecorder.recordBuiltinFallback(flowType.value(), "platform NOT_FOUND");
        }
        // UNAVAILABLE/DISABLED/INVALID: 失败关闭
        log.error("Platform default resolution failed (fail-closed): flowType={}, result={}",
                flowType, result);
        recordAudit(tenantId, clientId, flowType, result, "platform default fail-closed");
        return result;
    }

    private static FlowDefinition definitionOrNull(FlowResolutionResult result) {
        return result != null && result.isResolved()
                ? ((FlowResolutionResult.Resolved) result).definition()
                : null;
    }

    private void recordAudit(String tenantId, String clientId, FlowType flowType,
                             FlowResolutionResult result, String reason) {
        String ft = flowType != null ? flowType.value() : resolveFlowTypeFromResult(result);
        String source = null;
        String flowKey = null;
        Integer version = null;
        FlowResolutionAuditResult auditResult = FlowResolutionAuditResult.UNAVAILABLE;
        if (result instanceof FlowResolutionResult.Resolved) {
            FlowResolutionResult.Resolved r = (FlowResolutionResult.Resolved) result;
            source = r.source() != null ? r.source().value() : null;
            flowKey = r.flowKey();
            version = r.version();
            auditResult = FlowResolutionAuditResult.RESOLVED;
        } else if (result instanceof FlowResolutionResult.NotFound) {
            FlowResolutionResult.NotFound nf = (FlowResolutionResult.NotFound) result;
            source = nf.source() != null ? nf.source().value() : null;
            flowKey = nf.flowKey();
            auditResult = FlowResolutionAuditResult.NOT_FOUND;
        } else if (result instanceof FlowResolutionResult.Unavailable) {
            FlowResolutionResult.Unavailable u = (FlowResolutionResult.Unavailable) result;
            source = u.source() != null ? u.source().value() : null;
            flowKey = u.flowKey();
            auditResult = FlowResolutionAuditResult.UNAVAILABLE;
        } else if (result instanceof FlowResolutionResult.Disabled) {
            FlowResolutionResult.Disabled d = (FlowResolutionResult.Disabled) result;
            source = d.source() != null ? d.source().value() : null;
            flowKey = d.flowKey();
            version = d.version();
            auditResult = FlowResolutionAuditResult.DISABLED;
        } else if (result instanceof FlowResolutionResult.Invalid) {
            FlowResolutionResult.Invalid invalid = (FlowResolutionResult.Invalid) result;
            source = invalid.source() != null ? invalid.source().value() : null;
            flowKey = invalid.flowKey();
            version = invalid.version();
            auditResult = FlowResolutionAuditResult.INVALID;
        }
        if (metricsRecorder != null) {
            metricsRecorder.recordResolution(source, ft != null ? ft : "unknown", auditResult.value());
        }
        if (auditRecorder != null) {
            auditRecorder.record(tenantId, clientId, ft, source, flowKey, version, auditResult.value(), reason,
                    resolveRequestId());
        }
    }

    /**
     * 记录代码内置基线实际命中的解析结果。
     *
     * <p>内置 Flow 不由版本化 Catalog 发布，审计版本字段保持为空，避免伪造版本号。</p>
     */
    private void recordBuiltInResolution(String tenantId, String clientId, FlowType flowType,
                                         FlowDefinition builtIn, String reason) {
        String source = FlowSource.BUILT_IN.value();
        String flowTypeValue = flowType != null ? flowType.value() : "unknown";
        if (metricsRecorder != null) {
            metricsRecorder.recordResolution(source, flowTypeValue, FlowResolutionAuditResult.RESOLVED.value());
        }
        if (auditRecorder != null) {
            auditRecorder.record(tenantId, clientId, flowTypeValue, source, builtIn.flowKey(),
                    null, FlowResolutionAuditResult.RESOLVED.value(), reason, resolveRequestId());
        }
    }

    /**
     * 从解析结果中推导 Flow 类型字符串，用于 resolveByKey / resolveByVersion
     * 等没有显式 FlowType 入参的场景，避免审计表 flow_type NOT NULL 约束失败。
     */
    private String resolveFlowTypeFromResult(FlowResolutionResult result) {
        if (result instanceof FlowResolutionResult.Resolved) {
            FlowDefinition def = ((FlowResolutionResult.Resolved) result).definition();
            if (def != null && def.flowType() != null) {
                return def.flowType().value();
            }
        } else if (result instanceof FlowResolutionResult.NotFound) {
            FlowType type = ((FlowResolutionResult.NotFound) result).flowType();
            if (type != null) {
                return type.value();
            }
        }
        return "unknown";
    }

    private String resolveRequestId() {
        // 优先从请求级 Correlation 获取（由 AuthorizationServerCorrelationFilter 设置 ThreadLocal）
        String correlationId = AuthorizationServerCorrelation.current();
        if (correlationId != null && !correlationId.isEmpty()) {
            return correlationId;
        }
        // 回退到 OauthContext 显式属性
        try {
            if (OauthContextHolder.current().isPresent()) {
                OauthContext ctx = OauthContextHolder.current().get();
                String fromCtx = ctx.attribute("requestId");
                if (fromCtx != null && !fromCtx.isEmpty()) {
                    return fromCtx;
                }
            }
        } catch (Exception ignored) {
            // 上下文可能未绑定
        }
        return null;
    }

    private static FlowDefinition toDefinition(FlowResolutionResult result) {
        if (result instanceof FlowResolutionResult.Resolved) {
            return ((FlowResolutionResult.Resolved) result).definition();
        }
        return null;
    }

    private String resolveTenantId(String flowBindingKey) {
        // 优先从 OauthContext 获取
        try {
            if (OauthContextHolder.current().isPresent()) {
                OauthContext ctx = OauthContextHolder.current().get();
                String tenantId = ctx.attribute("tenantId");
                if (tenantId != null && !tenantId.isEmpty()) {
                    return tenantId;
                }
            }
        } catch (Exception ignored) {
            // 上下文可能未绑定
        }
        // 回退到 RequestLocalContextHolder
        return RequestLocalContextHolder.getTenantId();
    }

    private ApplicationClientFlowBinding findClientBinding(String tenantId, String clientId, String flowType) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        return bindingMapper.selectOne(new LambdaQueryWrapper<ApplicationClientFlowBinding>()
                .eq(ApplicationClientFlowBinding::getClientId, clientId)
                .eq(ApplicationClientFlowBinding::getFlowType, flowType));
    }

    private TenantFlowSelection findTenantSelection(String tenantId, String flowType) {
        if (tenantId == null || tenantId.isEmpty()) {
            return null;
        }
        return selectionRepository.getOne(new LambdaQueryWrapper<TenantFlowSelection>()
                .eq(TenantFlowSelection::getTenantId, tenantId)
                .eq(TenantFlowSelection::getFlowType, flowType));
    }
}
