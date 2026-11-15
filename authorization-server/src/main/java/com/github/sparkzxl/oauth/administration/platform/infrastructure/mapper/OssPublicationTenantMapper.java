package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTenant;

/**
 * OSS发布目标租户范围 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 22:02:58
 */
@Mapper
public interface OssPublicationTenantMapper extends BaseMapper<OssPublicationTenant> {

    /**
     * 批量读取目标租户范围。
     *
     * @param targetIds 发布目标ID集合
     * @return 租户范围明细
     */
    default List<OssPublicationTenant> findByTargetIds(List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(Wrappers.<OssPublicationTenant>lambdaQuery()
                .in(OssPublicationTenant::getTargetId, targetIds)
                .orderByAsc(OssPublicationTenant::getTargetId)
                .orderByAsc(OssPublicationTenant::getTenantId));
    }

    /**
     * 读取目标明确授权的租户标识。
     *
     * @param targetId 发布目标ID
     * @return 租户标识列表
     */
    default List<String> findTenantIdsByTargetId(Long targetId) {
        return selectList(Wrappers.<OssPublicationTenant>lambdaQuery()
                .select(OssPublicationTenant::getTenantId)
                .eq(OssPublicationTenant::getTargetId, targetId)
                .orderByAsc(OssPublicationTenant::getTenantId))
                .stream()
                .map(OssPublicationTenant::getTenantId)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 清除目标全部租户范围。
     *
     * @param targetId 发布目标ID
     * @return 实际删除行数
     */
    default int deleteByTargetId(Long targetId) {
        return delete(Wrappers.<OssPublicationTenant>lambdaUpdate()
                .eq(OssPublicationTenant::getTargetId, targetId));
    }

    /**
     * 登记目标租户范围。
     *
     * @param id        关系主键
     * @param targetId  发布目标ID
     * @param tenantId  租户标识
     * @param createdAt 创建时间
     * @param actor     操作主体
     * @return 实际影响行数
     */
    default int insertRelation(Long id, Long targetId, String tenantId,
                               LocalDateTime createdAt, String actor) {
        return insert(new OssPublicationTenant()
                .setId(id)
                .setTargetId(targetId)
                .setTenantId(tenantId)
                .setCreatedAt(createdAt)
                .setCreatedBy(actor));
    }

    /**
     * 统计目标租户范围。
     *
     * @param targetId 发布目标ID
     * @param tenantId 租户标识
     * @return 匹配数量
     */
    default Long countByTargetIdAndTenantId(Long targetId, String tenantId) {
        return selectCount(Wrappers.<OssPublicationTenant>lambdaQuery()
                .eq(OssPublicationTenant::getTargetId, targetId)
                .eq(OssPublicationTenant::getTenantId, tenantId));
    }

    /**
     * 清除租户在全部目标下的授权范围。
     *
     * @param tenantId 租户标识
     * @return 实际删除行数
     */
    default int deleteByTenantId(String tenantId) {
        return delete(Wrappers.<OssPublicationTenant>lambdaUpdate()
                .eq(OssPublicationTenant::getTenantId, tenantId));
    }
}
