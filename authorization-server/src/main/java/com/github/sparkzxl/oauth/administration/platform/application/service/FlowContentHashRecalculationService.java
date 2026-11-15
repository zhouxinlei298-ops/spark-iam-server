package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAccessGuard;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog.DatabaseVersionedFlowCatalog;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 已发布 Flow 定义内容摘要的一次性重算入口。
 *
 * <p>背景：结果边镜像列 {@code action} 退役后，{@link FlowContentHashCalculator} 不再把
 * {@code action} 计入摘要输入串，所有既有定义的摘要都会改变。摘要是运行期门禁
 * （{@code DatabaseVersionedFlowCatalog} 解析时用库中行重算并与存储值比对），因此代码切换
 * 必须与"按新算法重算并落库"同批完成，否则已发布 Flow 会被判定 {@code definitionHashMismatch}
 * 而不可解析。</p>
 *
 * <p>摘要输入包含 fastjson 规范化配置，无法用纯 SQL 重算，只能走应用侧。本入口默认只做预演
 * （{@code apply=false}），不修改任何数据；只有显式传入 {@code apply=true} 才写库。</p>
 *
 * <p>覆盖范围：平台默认定义（全租户共享）始终参与；租户自定义定义必须显式传入 {@code tenantId}，
 * 且该值必须等于调用方的有效租户上下文（复用 {@link TenantFlowAccessGuard}，
 * 跨租户写入一律失败关闭）。同时覆盖 {@code PUBLISHED} 与 {@code RETIRED}：版本固定
 * （version-pinned）的 Resume 会按精确版本加载已退役定义，同样经过摘要门禁。</p>
 *
 * <p>本类复用 {@link DatabaseVersionedFlowCatalog} 的摘要装配路径，避免出现"重算算法"与
 * "门禁算法"两套实现再次漂移。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlowContentHashRecalculationService {

    /**
     * 参与重算的定义状态。
     *
     * <p>已退役版本不做指针加载，但会被 version-pinned Resume 按精确版本加载，因此必须一起重算。</p>
     */
    private static final List<String> RECALCULATED_STATUSES = Collections.unmodifiableList(
            Arrays.asList("PUBLISHED", "RETIRED"));

    private final PlatformFlowDefinitionRepository platformFlowDefinitionRepository;
    private final TenantFlowDefinitionRepository tenantFlowDefinitionRepository;
    private final DatabaseVersionedFlowCatalog flowCatalog;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 重算平台默认定义与（可选）指定租户定义的内容摘要。
     *
     * <p>管理端点使用本方法：一次调用覆盖平台默认定义，并可按租户追加该租户的自定义定义。
     * 批量工具请改用 {@link #recalculatePlatform(boolean, String)} 与
     * {@link #recalculateTenant(boolean, String, String)}，避免在租户循环中重复扫描平台定义。</p>
     *
     * @param apply    是否落库；false 表示只读预演
     * @param tenantId 需要一并重算的租户，必须等于调用方的有效租户上下文；为空表示只重算平台默认定义
     * @param flowKey  仅重算指定 Flow 键；为空表示全部
     * @return 重算结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowContentHashRecalculationResult recalculate(boolean apply, String tenantId, String flowKey) {
        String normalizedTenantId = StringUtils.trimToNull(tenantId);
        String normalizedFlowKey = StringUtils.trimToNull(flowKey);
        if (normalizedTenantId != null) {
            // 先做租户一致性校验：跨租户调用在触达任何仓储前失败关闭。
            TenantFlowAccessGuard.assertTenantContext(normalizedTenantId,
                    currentTenantProvider.currentTenantId());
        }
        FlowContentHashRecalculationResult platform = recalculatePlatform(apply, normalizedFlowKey);
        if (normalizedTenantId != null) {
            return merge(platform, recalculateTenant(apply, normalizedTenantId, normalizedFlowKey));
        }
        log.info("Flow content hash recalculation covers platform definitions only; "
                + "pass tenantId inside that tenant's context to include its custom definitions");
        return platform;
    }

    /**
     * 仅重算平台默认定义（全租户共享，不受租户上下文限制）。
     *
     * @param apply   是否落库
     * @param flowKey 仅重算指定 Flow 键；为空表示全部
     * @return 重算结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowContentHashRecalculationResult recalculatePlatform(boolean apply, String flowKey) {
        String normalizedFlowKey = StringUtils.trimToNull(flowKey);
        FlowContentHashRecalculationResult result = new FlowContentHashRecalculationResult();
        result.setApplied(apply);
        recalculatePlatformDefinitions(apply, normalizedFlowKey, result);
        result.setRemainingMismatched(apply
                ? countRemainingPlatformMismatches(normalizedFlowKey)
                : result.getMismatched());
        log.info("Flow content hash recalculation finished: apply={}, scope=platform, flowKey={}, "
                        + "scanned={}, mismatched={}, updated={}, remainingMismatched={}",
                apply, normalizedFlowKey, result.getScanned(), result.getMismatched(),
                result.getUpdated(), result.getRemainingMismatched());
        return result;
    }

    /**
     * 仅重算指定租户的自定义定义。
     *
     * @param apply    是否落库
     * @param tenantId 目标租户，必须等于调用方的有效租户上下文
     * @param flowKey  仅重算指定 Flow 键；为空表示全部
     * @return 重算结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowContentHashRecalculationResult recalculateTenant(boolean apply, String tenantId, String flowKey) {
        String normalizedTenantId = StringUtils.trimToNull(tenantId);
        if (normalizedTenantId == null) {
            throw new IllegalArgumentException("租户ID不能为空");
        }
        String normalizedFlowKey = StringUtils.trimToNull(flowKey);
        // 租户自定义定义只能在自己的租户上下文中重算；跨租户调用在触达任何仓储前失败关闭。
        TenantFlowAccessGuard.assertTenantContext(normalizedTenantId,
                currentTenantProvider.currentTenantId());
        FlowContentHashRecalculationResult result = new FlowContentHashRecalculationResult();
        result.setApplied(apply);
        result.setTenantId(normalizedTenantId);
        recalculateTenantDefinitions(apply, normalizedTenantId, normalizedFlowKey, result);
        result.setRemainingMismatched(apply
                ? countRemainingTenantMismatches(normalizedTenantId, normalizedFlowKey)
                : result.getMismatched());
        log.info("Flow content hash recalculation finished: apply={}, scope=tenant, tenantId={}, flowKey={}, "
                        + "scanned={}, mismatched={}, updated={}, remainingMismatched={}",
                apply, normalizedTenantId, normalizedFlowKey, result.getScanned(),
                result.getMismatched(), result.getUpdated(), result.getRemainingMismatched());
        return result;
    }

    private static FlowContentHashRecalculationResult merge(FlowContentHashRecalculationResult first,
                                                            FlowContentHashRecalculationResult second) {
        FlowContentHashRecalculationResult merged = new FlowContentHashRecalculationResult();
        merged.setApplied(first.isApplied());
        merged.setTenantId(second.getTenantId());
        merged.setScanned(first.getScanned() + second.getScanned());
        merged.setMismatched(first.getMismatched() + second.getMismatched());
        merged.setUpdated(first.getUpdated() + second.getUpdated());
        merged.setRemainingMismatched(first.getRemainingMismatched() + second.getRemainingMismatched());
        merged.getEntries().addAll(first.getEntries());
        merged.getEntries().addAll(second.getEntries());
        return merged;
    }

    private void recalculatePlatformDefinitions(boolean apply, String flowKey,
                                                FlowContentHashRecalculationResult result) {
        LambdaQueryWrapper<PlatformFlowDefinition> query = new LambdaQueryWrapper<PlatformFlowDefinition>()
                .in(PlatformFlowDefinition::getStatus, RECALCULATED_STATUSES)
                .orderByAsc(PlatformFlowDefinition::getId);
        if (flowKey != null) {
            query.eq(PlatformFlowDefinition::getFlowKey, flowKey);
        }
        for (PlatformFlowDefinition definition : platformFlowDefinitionRepository.list(query)) {
            result.setScanned(result.getScanned() + 1);
            String calculatedHash = flowCatalog.calculatePlatformContentHash(definition);
            if (Objects.equals(definition.getContentHash(), calculatedHash)) {
                continue;
            }
            result.setMismatched(result.getMismatched() + 1);
            boolean updated = false;
            if (apply) {
                // 条件更新（compare-and-set）：仅在存储值仍是本次读到的值时写入，
                // 避免与并发发布互相覆盖。
                updated = platformFlowDefinitionRepository.update(platformHashUpdate(definition, calculatedHash));
                if (!updated) {
                    throw new IllegalStateException("平台 Flow 摘要重算写入失败，可能存在并发发布: flowKey="
                            + definition.getFlowKey() + ", version=" + definition.getVersion());
                }
                result.setUpdated(result.getUpdated() + 1);
            }
            result.getEntries().add(platformEntry(definition, calculatedHash, updated));
        }
    }

    private void recalculateTenantDefinitions(boolean apply, String tenantId, String flowKey,
                                              FlowContentHashRecalculationResult result) {
        LambdaQueryWrapper<TenantFlowDefinition> query = new LambdaQueryWrapper<TenantFlowDefinition>()
                // 显式带上租户键：与 MyBatis-Plus 租户拦截器的隐式条件保持一致，便于审计核对。
                .eq(TenantFlowDefinition::getTenantId, tenantId)
                .in(TenantFlowDefinition::getStatus, RECALCULATED_STATUSES)
                .orderByAsc(TenantFlowDefinition::getId);
        if (flowKey != null) {
            query.eq(TenantFlowDefinition::getFlowKey, flowKey);
        }
        for (TenantFlowDefinition definition : tenantFlowDefinitionRepository.list(query)) {
            result.setScanned(result.getScanned() + 1);
            String calculatedHash = flowCatalog.calculateTenantContentHash(definition);
            if (Objects.equals(definition.getContentHash(), calculatedHash)) {
                continue;
            }
            result.setMismatched(result.getMismatched() + 1);
            boolean updated = false;
            if (apply) {
                updated = tenantFlowDefinitionRepository.update(tenantHashUpdate(definition, calculatedHash));
                if (!updated) {
                    throw new IllegalStateException("租户 Flow 摘要重算写入失败，可能存在并发发布: tenantId="
                            + tenantId + ", flowKey=" + definition.getFlowKey()
                            + ", version=" + definition.getVersion());
                }
                result.setUpdated(result.getUpdated() + 1);
            }
            result.getEntries().add(tenantEntry(tenantId, definition, calculatedHash, updated));
        }
    }

    private static LambdaUpdateWrapper<PlatformFlowDefinition> platformHashUpdate(
            PlatformFlowDefinition definition, String calculatedHash) {
        LambdaUpdateWrapper<PlatformFlowDefinition> update = new LambdaUpdateWrapper<PlatformFlowDefinition>()
                .eq(PlatformFlowDefinition::getId, definition.getId());
        if (definition.getContentHash() == null) {
            update.isNull(PlatformFlowDefinition::getContentHash);
        } else {
            update.eq(PlatformFlowDefinition::getContentHash, definition.getContentHash());
        }
        return update.set(PlatformFlowDefinition::getContentHash, calculatedHash);
    }

    private static LambdaUpdateWrapper<TenantFlowDefinition> tenantHashUpdate(
            TenantFlowDefinition definition, String calculatedHash) {
        LambdaUpdateWrapper<TenantFlowDefinition> update = new LambdaUpdateWrapper<TenantFlowDefinition>()
                .eq(TenantFlowDefinition::getId, definition.getId())
                .eq(TenantFlowDefinition::getTenantId, definition.getTenantId());
        if (definition.getContentHash() == null) {
            update.isNull(TenantFlowDefinition::getContentHash);
        } else {
            update.eq(TenantFlowDefinition::getContentHash, definition.getContentHash());
        }
        return update.set(TenantFlowDefinition::getContentHash, calculatedHash);
    }

    private int countRemainingPlatformMismatches(String flowKey) {
        int remaining = 0;
        LambdaQueryWrapper<PlatformFlowDefinition> platformQuery =
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .in(PlatformFlowDefinition::getStatus, RECALCULATED_STATUSES);
        if (flowKey != null) {
            platformQuery.eq(PlatformFlowDefinition::getFlowKey, flowKey);
        }
        for (PlatformFlowDefinition definition : platformFlowDefinitionRepository.list(platformQuery)) {
            if (!Objects.equals(definition.getContentHash(),
                    flowCatalog.calculatePlatformContentHash(definition))) {
                remaining++;
            }
        }
        return remaining;
    }

    private int countRemainingTenantMismatches(String tenantId, String flowKey) {
        LambdaQueryWrapper<TenantFlowDefinition> query = new LambdaQueryWrapper<TenantFlowDefinition>()
                .eq(TenantFlowDefinition::getTenantId, tenantId)
                .in(TenantFlowDefinition::getStatus, RECALCULATED_STATUSES);
        if (flowKey != null) {
            query.eq(TenantFlowDefinition::getFlowKey, flowKey);
        }
        int remaining = 0;
        for (TenantFlowDefinition definition : tenantFlowDefinitionRepository.list(query)) {
            if (!Objects.equals(definition.getContentHash(),
                    flowCatalog.calculateTenantContentHash(definition))) {
                remaining++;
            }
        }
        return remaining;
    }

    private static FlowContentHashRecalculationResult.Entry platformEntry(PlatformFlowDefinition definition,
                                                                          String calculatedHash,
                                                                          boolean updated) {
        FlowContentHashRecalculationResult.Entry entry = new FlowContentHashRecalculationResult.Entry();
        entry.setSource("PLATFORM_DEFAULT");
        entry.setFlowKey(definition.getFlowKey());
        entry.setVersion(definition.getVersion());
        entry.setStatus(definition.getStatus());
        entry.setStoredHash(definition.getContentHash());
        entry.setCalculatedHash(calculatedHash);
        entry.setUpdated(updated);
        return entry;
    }

    private static FlowContentHashRecalculationResult.Entry tenantEntry(String tenantId,
                                                                        TenantFlowDefinition definition,
                                                                        String calculatedHash,
                                                                        boolean updated) {
        FlowContentHashRecalculationResult.Entry entry = new FlowContentHashRecalculationResult.Entry();
        entry.setSource("TENANT_CUSTOM");
        entry.setTenantId(tenantId);
        entry.setFlowKey(definition.getFlowKey());
        entry.setVersion(definition.getVersion());
        entry.setStatus(definition.getStatus());
        entry.setStoredHash(definition.getContentHash());
        entry.setCalculatedHash(calculatedHash);
        entry.setUpdated(updated);
        return entry;
    }
}
