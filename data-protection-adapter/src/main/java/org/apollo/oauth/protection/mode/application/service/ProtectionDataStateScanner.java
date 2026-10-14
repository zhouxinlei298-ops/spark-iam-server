package org.apollo.oauth.protection.mode.application.service;

import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.protection.mode.domain.model.ProtectionDataState;
import org.apollo.oauth.protection.mode.domain.model.ProtectionFieldScanCounts;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.task.application.service.ProtectionBulkBusinessGateway;
import org.apollo.oauth.protection.task.application.service.ProtectionBulkFieldConverter;
import org.springframework.stereotype.Component;

/**
 * 按租户和字段推导明细数据状态。
 *
 * <p>扫描只使用 SQL 聚合计数和投影完整性判断，不加载业务明文、密文或信封内容。空业务值不参与明文/密文
 * 形态判断；投影对空值是孤儿投影，必须在切换前修复。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionDataStateScanner {

    private final ProtectedFieldValueRepository projectionRepository;
    private final ProtectionBulkBusinessGateway businessGateway;

    /**
     * 创建明细数据状态扫描器。
     *
     * @param projectionRepository 保护投影仓储
     * @param businessGateway      宿主业务聚合端口
     */
    public ProtectionDataStateScanner(ProtectedFieldValueRepository projectionRepository,
                                      ProtectionBulkBusinessGateway businessGateway) {
        this.projectionRepository = projectionRepository;
        this.businessGateway = businessGateway;
    }

    /**
     * 扫描一个字段的 SQL 聚合事实。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @return 聚合计数
     */
    public ProtectionFieldScanCounts scan(String tenantId, String ownerType, String fieldCode) {
        if (StringUtils.isAnyBlank(tenantId, ownerType, fieldCode)) {
            throw new IllegalArgumentException("protection field scan scope is required");
        }
        if (!businessGateway.supports(ownerType)) {
            throw new IllegalStateException("存在未支持扫描的保护主体类型：" + ownerType);
        }
        String envelopePrefix = ProtectionBulkFieldConverter.ADP_ENVELOPE_PREFIX;
        return new ProtectionFieldScanCounts(
                businessGateway.countOwners(ownerType),
                businessGateway.countProtectedFieldOwners(ownerType, fieldCode, envelopePrefix),
                businessGateway.countPlainFieldOwners(ownerType, fieldCode, envelopePrefix),
                projectionRepository.countByScope(tenantId, ownerType, fieldCode),
                projectionRepository.countCompleteByScope(tenantId, ownerType, fieldCode));
    }

    /**
     * 推导一个字段的明细数据状态。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @return PLAIN、PROTECTED、MIXED 或 INVALID
     */
    public ProtectionDataState deriveFieldState(String tenantId, String ownerType, String fieldCode) {
        return deriveFieldState(scan(tenantId, ownerType, fieldCode));
    }

    /**
     * 判断字段当前是否已经达到目标状态。
     *
     * <p>没有任何非空业务值且没有投影的字段是空字段；空字段不参与明文/密文形态判断，
     * 因而同时兼容 {@code PLAIN} 与 {@code PROTECTED} 目标，避免一键加密把无值字段误判为校验失败。</p>
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @param target    目标数据状态
     * @return 已达到目标状态或属于空字段时返回 true
     */
    public boolean isTargetState(String tenantId, String ownerType, String fieldCode, ProtectionDataState target) {
        if (target == null) {
            throw new IllegalArgumentException("target protection data state is required");
        }
        ProtectionFieldScanCounts counts = scan(tenantId, ownerType, fieldCode);
        if (isEmptyField(counts)) {
            return true;
        }
        return deriveFieldState(counts) == target;
    }

    private ProtectionDataState deriveFieldState(ProtectionFieldScanCounts counts) {
        if (counts.getProjectionCount() > counts.getOwnerCount()
                || counts.getCompleteProjectionCount() != counts.getProjectionCount()) {
            return ProtectionDataState.INVALID;
        }
        if (counts.getProtectedBusinessCount() > 0 && counts.getPlainBusinessCount() > 0) {
            return ProtectionDataState.MIXED;
        }
        if (counts.getProtectedBusinessCount() > 0) {
            return counts.getProjectionCount() == counts.getProtectedBusinessCount()
                    ? ProtectionDataState.PROTECTED : ProtectionDataState.MIXED;
        }
        if (counts.getPlainBusinessCount() > 0) {
            return counts.getProjectionCount() == 0
                    ? ProtectionDataState.PLAIN : ProtectionDataState.MIXED;
        }
        return counts.getProjectionCount() == 0
                ? ProtectionDataState.PLAIN : ProtectionDataState.INVALID;
    }

    private boolean isEmptyField(ProtectionFieldScanCounts counts) {
        return counts.getProtectedBusinessCount() == 0
                && counts.getPlainBusinessCount() == 0
                && counts.getProjectionCount() == 0;
    }
}
