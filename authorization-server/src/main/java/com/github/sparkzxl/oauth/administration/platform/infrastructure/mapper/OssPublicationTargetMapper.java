package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;

/**
 * OSS配置发布目标 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 15:28:24
 */
@Mapper
public interface OssPublicationTargetMapper extends BaseMapper<OssPublicationTarget> {

    /**
     * 读取全部受控发布目标。
     *
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findAllTargets();

    /**
     * 登记新目标，初始化发布版本和防护令牌。
     *
     * @param id                        待保存或读取的记录主键
     * @param namespaceId               Nacos实际命名空间ID
     * @param groupName                 Nacos分组名称
     * @param dataId                    允许发布的固定DataId
     * @param serviceCode               授权消费服务身份
     * @param name                      管理定义的展示名称
     * @param tenantScope               明确的ALL或SELECTED租户范围
     * @param enabled                   目标或绑定启用标记
     * @param createdAt                 记录创建的UTC时间
     * @param actor                     可信操作主体标识
     * @param initialRevision           初始修订号
     * @param initialVersion            初始版本号
     * @param initialPublicationVersion 初始发布版本号
     * @param initialFencingToken       初始防护令牌
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int insertManagedTarget(
            @Param("id") Long id,
            @Param("namespaceId") String namespaceId,
            @Param("groupName") String groupName,
            @Param("dataId") String dataId,
            @Param("serviceCode") String serviceCode,
            @Param("name") String name,
            @Param("tenantScope") String tenantScope,
            @Param("enabled") Integer enabled,
            @Param("initialRevision") Long initialRevision,
            @Param("initialVersion") Long initialVersion,
            @Param("initialPublicationVersion") Long initialPublicationVersion,
            @Param("initialFencingToken") Long initialFencingToken,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("actor") String actor);

    /**
     * 读取目标定义快照，后续须通过版本条件更新取得修改权。
     *
     * @param targetId 受控发布目标主键
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    List<OssPublicationTarget> findManagedTarget(@Param("targetId") Long targetId);

    /**
     * 按原版本递增目标版本，作为目标及关联关系变更的共同事务入口。
     *
     * @param targetId 受控发布目标主键
     * @param version  读取目标时获得的原版本号
     * @return 实际影响行数；返回 0 表示目标不存在或版本已并发变更
     */
    int advanceTargetVersion(@Param("targetId") Long targetId, @Param("version") long version);

    /**
     * 在可写事务中取得目标修改权并返回用于校验命令的原快照。
     *
     * @param targetId 受控发布目标主键
     * @return 目标快照列表；目标不存在时为空
     * @throws IllegalStateException 不在可写事务中或版本条件更新失败时抛出
     */
    default List<OssPublicationTarget> claimManagedTarget(Long targetId) {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                || org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("target claim requires a writable transaction");
        }
        List<OssPublicationTarget> previous = findManagedTarget(targetId);
        if (!previous.isEmpty() && advanceTargetVersion(targetId, previous.get(0).getVersion()) != 1) {
            throw new IllegalStateException("发布目标并发变更，请重试");
        }
        return previous;
    }

    /**
     * 按版本更新目标定义并递增修订号。
     *
     * @param namespaceId Nacos实际命名空间ID
     * @param groupName   Nacos分组名称
     * @param dataId      允许发布的固定DataId
     * @param serviceCode 授权消费服务身份
     * @param name        管理定义的展示名称
     * @param tenantScope 明确的ALL或SELECTED租户范围
     * @param enabled     目标或绑定启用标记
     * @param updatedAt   记录更新的UTC时间
     * @param actor       可信操作主体标识
     * @param targetId    受控发布目标主键
     * @param version     预期的乐观锁版本
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int updateManagedTarget(@Param("namespaceId") String namespaceId,
                            @Param("groupName") String groupName,
                            @Param("dataId") String dataId,
                            @Param("serviceCode") String serviceCode,
                            @Param("name") String name,
                            @Param("tenantScope") String tenantScope,
                            @Param("enabled") Integer enabled,
                            @Param("updatedAt") LocalDateTime updatedAt,
                            @Param("actor") String actor,
                            @Param("targetId") Long targetId,
                            @Param("version") Long version);

    /**
     * 读取已启用的发布目标。
     *
     * @param enabled 启用标记
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findEnabledTargets(@Param("enabled") Integer enabled);

    /**
     * 读取启用或仍有待确认任务的发布目标。
     *
     * @param enabled 启用标记
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findDispatchableTargets(@Param("enabled") Integer enabled);

    /**
     * 读取指定主键集合中已启用的发布目标。
     *
     * @param targetIds 发布目标主键集合
     * @param enabled   启用标记
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findEnabledTargetsByIds(@Param("targetIds") List<Long> targetIds,
                                                       @Param("enabled") Integer enabled);

    /**
     * 按受控Nacos身份读取发布目标。
     *
     * @param namespaceId Nacos实际命名空间ID
     * @param groupName   Nacos分组名称
     * @param dataId      允许发布的固定DataId
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findTargetByIdentity(@Param("namespaceId") String namespaceId,
                                                    @Param("groupName") String groupName,
                                                    @Param("dataId") String dataId);

    /**
     * 读取服务身份匹配的启用目标。
     *
     * @param serviceCode 授权消费服务身份
     * @param enabled     启用标记
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssPublicationTarget> findTargetsForService(@Param("serviceCode") String serviceCode, @Param("enabled") Integer enabled);
}
