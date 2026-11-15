package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCapabilityEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckOperationEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket.OssStorageCheckStatementState;

/**
 * OSS存储检查任务 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 15:28:24
 */
@Mapper
public interface OssStorageCheckTaskMapper extends BaseMapper<OssStorageCheckTask> {

    /**
     * 登记指定配置版本的待执行桶检查任务。
     *
     * @param id                  待保存或读取的记录主键
     * @param operationId         管理操作的幂等标识
     * @param configId            全局存储配置主键
     * @param revision            指定配置修订版本
     * @param operationType       受控桶检查或创建操作编码
     * @param createdAt           记录创建的UTC时间
     * @param actor               可信操作主体标识
     * @param initialFencingToken 初始防护令牌
     * @param state               受控检查状态契约值
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int insertCheckTask(@Param("id") Long id,
                        @Param("operationId") String operationId,
                        @Param("configId") Long configId,
                        @Param("revision") Long revision,
                        @Param("operationType") OssStorageCheckOperationEnum operationType,
                        @Param("createdAt") LocalDateTime createdAt,
                        @Param("actor") String actor,
                        @Param("initialFencingToken") Long initialFencingToken,
                        @Param("state") OssStorageCheckStatementState state);

    /**
     * 读取配置最近一次检查任务。
     *
     * @param configId 全局存储配置主键
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssStorageCheckTask> findLatestCheck(@Param("configId") Long configId);

    /**
     * 读取配置指定版本最近一次私有桶验证或创建任务，状态和结果由仓储层判断。
     *
     * @param configId   全局存储配置主键
     * @param revision   指定配置修订版本
     * @param operations 受控桶检查操作编码
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssStorageCheckTask> findLatestBucketCheck(
            @Param("configId") Long configId,
            @Param("revision") Long revision,
            @Param("operations") Collection<String> operations);

    /**
     * 统计配置当前未完成的检查任务。
     *
     * @param configId 全局存储配置主键
     * @param state    受控检查状态契约值
     * @return 匹配条件的记录数量
     */
    Long countActiveByConfigId(@Param("configId") Long configId,
                               @Param("state") OssStorageCheckStatementState state);

    /**
     * 锁定可领取且同配置没有有效执行任务的检查记录。
     *
     * @param expiredAt 允许回收检查租约的UTC时间
     * @param busyAfter 判定其他任务仍在执行的UTC时间
     * @param state     state参数
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssStorageCheckTask> findNextCheck(
            @Param("expiredAt") LocalDateTime expiredAt,
            @Param("busyAfter") LocalDateTime busyAfter,
            @Param("state") OssStorageCheckStatementState state);

    /**
     * 拒绝检查期间配置已变更的任务。
     *
     * @param finishedAt 任务结束的UTC时间
     * @param taskId     检查任务主键
     * @param state         state参数
     * @param previousToken 任务开始时读取的防护令牌
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int rejectChangedConfiguration(@Param("finishedAt") LocalDateTime finishedAt,
                                   @Param("taskId") Long taskId,
                                   @Param("previousToken") long previousToken,
                                   @Param("state") OssStorageCheckStatementState state);

    /**
     * 检查同配置是否存在其他有效租约，防止并发供应商操作。
     *
     * @param configId 全局存储配置主键
     * @param taskId   检查任务主键
     * @param now      用于租约校验的当前UTC时间
     * @param state    state参数
     * @return 匹配条件的记录数量
     */
    Long countOtherRunningChecks(@Param("configId") Long configId,
                                 @Param("taskId") Long taskId,
                                 @Param("now") LocalDateTime now,
                                 @Param("state") OssStorageCheckStatementState state);

    /**
     * 写入检查实例、租约期限和递增防护令牌。
     *
     * @param startedAt    任务开始的UTC时间
     * @param owner        执行任务的实例标识
     * @param lockedUntil  新租约的UTC到期时间
     * @param fencingToken 递增防护令牌，拒绝过期执行者
     * @param taskId       检查任务主键
     * @param state        state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int startCheck(@Param("startedAt") LocalDateTime startedAt,
                   @Param("owner") String owner,
                   @Param("lockedUntil") LocalDateTime lockedUntil,
                   @Param("fencingToken") Long fencingToken,
                   @Param("taskId") Long taskId,
                   @Param("state") OssStorageCheckStatementState state);

    /**
     * 仅有效实例、令牌与租约可以确认检查结果。
     *
     * @param status       目标处理状态编码
     * @param capability   当前供应商能力结果编码
     * @param resultJson   不含凭据的受控检查结果JSON
     * @param errorCode    不含供应商敏感详情的错误编码
     * @param finishedAt   任务结束的UTC时间
     * @param taskId       检查任务主键
     * @param fencingToken 递增防护令牌，拒绝过期执行者
     * @param owner        执行任务的实例标识
     * @param now          用于租约校验的当前UTC时间
     * @param state        state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int completeCheck(@Param("status") OssStorageCheckStatusEnum status,
                      @Param("capability") OssStorageCapabilityEnum capability,
                      @Param("resultJson") String resultJson,
                      @Param("errorCode") String errorCode,
                      @Param("finishedAt") LocalDateTime finishedAt,
                      @Param("taskId") Long taskId,
                      @Param("fencingToken") Long fencingToken,
                      @Param("owner") String owner,
                      @Param("now") LocalDateTime now,
                      @Param("state") OssStorageCheckStatementState state);
}
