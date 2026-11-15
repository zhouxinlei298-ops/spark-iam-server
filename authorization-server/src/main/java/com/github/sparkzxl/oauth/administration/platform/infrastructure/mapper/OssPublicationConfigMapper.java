package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationConfig;

/**
 * OSS发布目标配置挂载 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 22:02:58
 */
@Mapper
public interface OssPublicationConfigMapper extends BaseMapper<OssPublicationConfig> {

    /**
     * 批量读取目标配置挂载。
     *
     * @param targetIds 发布目标ID集合
     * @return 挂载明细
     */
    default List<OssPublicationConfig> findByTargetIds(List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(Wrappers.<OssPublicationConfig>lambdaQuery()
                .in(OssPublicationConfig::getTargetId, targetIds)
                .orderByAsc(OssPublicationConfig::getTargetId)
                .orderByAsc(OssPublicationConfig::getConfigId));
    }

    /**
     * 读取目标显式挂载的配置主键。
     *
     * @param targetId 发布目标ID
     * @return 配置ID列表
     */
    default List<Long> findConfigIdsByTargetId(Long targetId) {
        return selectList(Wrappers.<OssPublicationConfig>lambdaQuery()
                .select(OssPublicationConfig::getConfigId)
                .eq(OssPublicationConfig::getTargetId, targetId)
                .orderByAsc(OssPublicationConfig::getConfigId))
                .stream()
                .map(OssPublicationConfig::getConfigId)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 读取挂载指定配置的目标主键。
     *
     * @param configId 存储配置ID
     * @return 发布目标ID列表
     */
    default List<Long> findTargetIdsByConfigId(Long configId) {
        return selectList(Wrappers.<OssPublicationConfig>lambdaQuery()
                .select(OssPublicationConfig::getTargetId)
                .eq(OssPublicationConfig::getConfigId, configId)
                .orderByAsc(OssPublicationConfig::getTargetId))
                .stream()
                .map(OssPublicationConfig::getTargetId)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 统计配置挂载引用。
     *
     * @param configId 存储配置ID
     * @return 引用数量
     */
    default Long countByConfigId(Long configId) {
        return selectCount(Wrappers.<OssPublicationConfig>lambdaQuery()
                .eq(OssPublicationConfig::getConfigId, configId));
    }

    /**
     * 清除目标全部配置挂载。
     *
     * @param targetId 发布目标ID
     * @return 实际删除行数
     */
    default int deleteByTargetId(Long targetId) {
        return delete(Wrappers.<OssPublicationConfig>lambdaUpdate()
                .eq(OssPublicationConfig::getTargetId, targetId));
    }

    /**
     * 登记目标配置挂载。
     *
     * @param id        关系主键
     * @param targetId  发布目标ID
     * @param configId  存储配置ID
     * @param createdAt 创建时间
     * @param actor     操作主体
     * @return 实际影响行数
     */
    default int insertRelation(Long id, Long targetId, Long configId,
                               LocalDateTime createdAt, String actor) {
        return insert(new OssPublicationConfig()
                .setId(id)
                .setTargetId(targetId)
                .setConfigId(configId)
                .setCreatedAt(createdAt)
                .setCreatedBy(actor));
    }
}
