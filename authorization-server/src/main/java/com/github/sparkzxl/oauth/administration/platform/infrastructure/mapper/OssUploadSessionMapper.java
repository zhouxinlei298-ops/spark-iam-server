package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadSessionStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file.OssUploadStatementState;

/**
 * 文件分片上传会话 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 15:28:24
 */
@Mapper
public interface OssUploadSessionMapper extends BaseMapper<OssUploadSession> {

    /**
     * 原子完成普通上传意图，仅未过期、未被清理的初始化状态可登记。
     *
     * @param session 固定租户、主体及版本的普通上传意图
     * @param record  待提交的附件记录与验证证据
     * @param etag    存储提供方对象标签
     * @param now     当前UTC时间
     * @param state   state参数
     * @return 成功更新行数；0表示过期、清理或状态竞争
     */
    @InterceptorIgnore(tenantLine = "true")
    int completeIncoming(
            @Param("session") OssUploadSession session,
            @Param("record") OssUploadRecord record,
            @Param("etag") String etag,
            @Param("now") LocalDateTime now,
            @Param("state") OssUploadStatementState state);

    /**
     * 重建普通上传失败责任；活动清理租约存在时不修改，不覆盖已完成附件。
     *
     * @param session 固定归属的普通上传意图
     * @param now     当前UTC时间
     * @param state   state参数
     * @return 实际更新行数
     */
    @InterceptorIgnore(tenantLine = "true")
    int queueIncomingCleanup(
            @Param("session") OssUploadSession session,
            @Param("now") LocalDateTime now,
            @Param("state") OssUploadStatementState state);

    // 全局管理查询不依赖请求线程租户；用户会话查询显式限定可信租户及主体。

    /**
     * 保存普通上传的本地校验摘要，进入待回读验证状态。
     *
     * @param sha256    完整文件的SHA-256摘要
     * @param sessionId 服务端生成的会话标识
     * @param state     state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int markUploaded(@Param("sha256") String sha256,
                     @Param("sessionId") String sessionId,
                     @Param("state") OssUploadStatementState state);

    /**
     * 仅将初始化中的会话转为上传中，保存供应商ID与签名有效期。
     *
     * @param providerUploadId 仅在服务端保存的供应商上传ID
     * @param expiresAt        签名有效期覆盖的UTC到期时间
     * @param sessionId        服务端生成的会话标识
     * @param state            state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int markInitialized(
            @Param("providerUploadId") String providerUploadId,
            @Param("expiresAt") LocalDateTime expiresAt,
            @Param("sessionId") String sessionId,
            @Param("state") OssUploadStatementState state);

    /**
     * 仅释放匹配版本和租约的会话，保留验证重试状态。
     *
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param state     state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int markVerificationRetry(
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("state") OssUploadStatementState state);

    /**
     * 保留取消会话的待清理标记直到签名过期。
     *
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param state     state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int markAbortedCleanup(
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("state") OssUploadStatementState state);

    /**
     * 读取指定条数内到期且没有有效租约的待清理会话。
     *
     * @param expiresBefore 仅选择在此UTC时间之前到期的会话
     * @param retryBefore   允许领取的重试时间上界
     * @param leaseBefore   可替换租约的到期时间上界
     * @param limit         单次领取记录上限
     * @param state         受控上传状态契约值
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    List<OssUploadSession> findExpiredForCleanup(
            @Param("expiresBefore") LocalDateTime expiresBefore,
            @Param("retryBefore") LocalDateTime retryBefore,
            @Param("leaseBefore") LocalDateTime leaseBefore,
            @Param("limit") int limit,
            @Param("state") OssUploadStatementState state);

    /**
     * 按版本与过期条件领取清理租约并递增防护令牌。
     *
     * @param lease         当前持有租约的实例令牌
     * @param lockedUntil   新租约的UTC到期时间
     * @param sessionId     服务端生成的会话标识
     * @param version       预期的乐观锁版本
     * @param expiresBefore 仅选择在此UTC时间之前到期的会话
     * @param leaseBefore   可替换租约的到期时间上界
     * @param state         state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int claimCleanup(
            @Param("lease") String lease,
            @Param("lockedUntil") LocalDateTime lockedUntil,
            @Param("sessionId") String sessionId,
            @Param("version") Long version,
            @Param("expiresBefore") LocalDateTime expiresBefore,
            @Param("leaseBefore") LocalDateTime leaseBefore,
            @Param("state") OssUploadStatementState state);

    /**
     * 统计配置关联的上传会话。
     *
     * @param configId 全局存储配置主键
     * @return 匹配条件的记录数量
     */
    @InterceptorIgnore(tenantLine = "true")
    Long countByConfigId(@Param("configId") Long configId);

    /**
     * 仅有效租约可以确认清理完成并释放会话锁。
     *
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param now       用于租约校验的当前UTC时间
     * @param state     state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int finishCleanup(
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("now") LocalDateTime now,
            @Param("state") OssUploadStatementState state);

    /**
     * 记录清理失败和下一次重试时间，释放当前租约。
     *
     * @param nextRetryAt 下次允许执行重试的UTC时间
     * @param sessionId   服务端生成的会话标识
     * @param lease       当前持有租约的实例令牌
     * @param version     预期的乐观锁版本
     * @param state       state参数
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int retryCleanup(
            @Param("nextRetryAt") LocalDateTime nextRetryAt,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("state") OssUploadStatementState state);

    /**
     * 仅持有有效租约时保存真实分片和最终对象清理证据。
     *
     * @param evidenceJson 不含签名URL的验证与清理证据JSON
     * @param sessionId    服务端生成的会话标识
     * @param lease        当前持有租约的实例令牌
     * @param version      预期的乐观锁版本
     * @param now          用于租约校验的当前UTC时间
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int saveVerificationEvidence(
            @Param("evidenceJson") String evidenceJson,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("now") LocalDateTime now);

    /**
     * 仅持有有效租约时延长签名有效期并释放锁。
     *
     * @param expiresAt 签名有效期覆盖的UTC到期时间
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param now       用于租约校验的当前UTC时间
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int renewSignedUrlExpiry(
            @Param("expiresAt") LocalDateTime expiresAt,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("now") LocalDateTime now);

    /**
     * 仅释放指定版本及实例持有的租约。
     *
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int releaseLease(
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version);

    /**
     * 按可信租户与主体读取最新的会话或摘要提示记录。
     *
     * @param tenantId       经过认证或管理校验的租户标识
     * @param ownerSubjectId 可信的文件归属主体标识
     * @param sessionId      服务端生成的会话标识
     * @param hint           仅当前租户和主体可查询的会话或摘要提示
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    List<OssUploadSession> findOwnedSession(
            @Param("tenantId") String tenantId,
            @Param("ownerSubjectId") String ownerSubjectId,
            @Param("sessionId") String sessionId,
            @Param("hint") String hint);

    /**
     * 将未完成的初始化标记为失败并保留清理任务。
     *
     * @param sessionId 服务端生成的会话标识
     * @param state     受控上传状态契约值
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int markInitializationFailed(@Param("sessionId") String sessionId,
                                 @Param("state") OssUploadStatementState state);

    /**
     * 按归属、版本与有效期原子领取上传操作租约。
     *
     * @param status         目标处理状态编码
     * @param lease          当前持有租约的实例令牌
     * @param lockedUntil    新租约的UTC到期时间
     * @param sessionId      服务端生成的会话标识
     * @param tenantId       经过认证或管理校验的租户标识
     * @param ownerSubjectId 可信的文件归属主体标识
     * @param version        预期的乐观锁版本
     * @param expiresAfter   会话必须在此UTC时间之后有效
     * @param leaseBefore    可替换租约的到期时间上界
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int claimSession(
            @Param("status") OssUploadSessionStatusEnum status,
            @Param("lease") String lease,
            @Param("lockedUntil") LocalDateTime lockedUntil,
            @Param("sessionId") String sessionId,
            @Param("tenantId") String tenantId,
            @Param("ownerSubjectId") String ownerSubjectId,
            @Param("version") Long version,
            @Param("expiresAfter") LocalDateTime expiresAfter,
            @Param("leaseBefore") LocalDateTime leaseBefore);

    /**
     * 检查版本和租约有效期后更新处理状态。
     *
     * @param status    目标处理状态编码
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param now       用于租约校验的当前UTC时间
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int checkpointLease(
            @Param("status") OssUploadSessionStatusEnum status,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("now") LocalDateTime now);

    /**
     * 将持有匹配租约的会话标记为内容验证失败。
     *
     * @param errorCode 不含供应商敏感详情的错误编码
     * @param sessionId 服务端生成的会话标识
     * @param lease     当前持有租约的实例令牌
     * @param version   预期的乐观锁版本
     * @param state     受控上传状态契约值
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int rejectContent(
            @Param("errorCode") String errorCode,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("state") OssUploadStatementState state);

    /**
     * 按有效租约确认附件登记，保存真实大小、摘要和类型。
     *
     * @param attachmentId 已登记附件的主键
     * @param completedAt  附件登记完成的UTC时间
     * @param verifiedSize 实际校验的对象字节数
     * @param sha256       完整文件的SHA-256摘要
     * @param mediaType    实际检测的媒体类型
     * @param etag         供应商返回的对象ETag
     * @param sessionId    服务端生成的会话标识
     * @param lease        当前持有租约的实例令牌
     * @param version      预期的乐观锁版本
     * @param now          用于租约校验的当前UTC时间
     * @param state        受控上传状态契约值
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    @InterceptorIgnore(tenantLine = "true")
    int completeSession(
            @Param("attachmentId") Long attachmentId,
            @Param("completedAt") LocalDateTime completedAt,
            @Param("verifiedSize") Long verifiedSize,
            @Param("sha256") String sha256,
            @Param("mediaType") String mediaType,
            @Param("etag") String etag,
            @Param("sessionId") String sessionId,
            @Param("lease") String lease,
            @Param("version") Long version,
            @Param("now") LocalDateTime now,
            @Param("state") OssUploadStatementState state);
}
