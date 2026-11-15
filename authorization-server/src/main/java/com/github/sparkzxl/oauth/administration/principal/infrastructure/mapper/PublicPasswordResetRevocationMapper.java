package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;

import java.util.List;

/**
 * 密码重置撤销待办 Mapper，显式绑定可信租户及完整联合键。
 * 仅暴露完整键追加、读取及状态转换；系统扫描是唯一跨租户维护入口。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Mapper
public interface PublicPasswordResetRevocationMapper {
    /**
     * 按完整联合键追加；重复键仍抛异常，不忽略冲突。
     *
     * @param intent 初始状态与时间已固定的撤销待办
     * @return 插入成功时的影响行数；联合键冲突抛出数据库异常
     */
    @InterceptorIgnore(tenantLine = "true")
    int insertIntent(@Param("intent") PublicPasswordResetRevocation intent);

    /**
     * 只读内部待办，不作为浏览器恢复授权依据。
     *
     * @param tenantId 已验证的租户标识
     * @param flowId   固定流程 UUID
     * @return 指定租户和流程的待办；不存在时返回 null
     */
    @InterceptorIgnore(tenantLine = "true")
    PublicPasswordResetRevocation find(@Param("tenant") String tenantId, @Param("flow") String flowId);

    /**
     * 系统维护专用跨租户扫描，仅返回可信数据库中的租户与流程键。
     * 使用完整键游标轮转，失败记录不会永久占据批首；不向 HTTP 或应用用例暴露。
     *
     * @param now         当前 UTC Unix 毫秒
     * @param afterTenant 上批最后租户，初始为空字符串
     * @param afterFlow   上批最后流程，初始为空字符串
     * @param limit       本批最大数量，由启动校验后的配置提供
     * @return 到期待办的最小键投影，不包含主体或凭据
     */
    @InterceptorIgnore(tenantLine = "true")
    List<PublicPasswordResetRevocation> scanDue(@Param("now") long now,
                                                @Param("afterTenant") String afterTenant,
                                                @Param("afterFlow") String afterFlow,
                                                @Param("limit") int limit);

    /**
     * 在短事务内原子认领；过期认领可重试，累计次数不重置。
     *
     * @param tenant      已验证的租户标识
     * @param flow        固定流程 UUID
     * @param now         当前 UTC Unix 毫秒
     * @param lease       本次认领截止时间，UTC Unix 毫秒
     * @param maxAttempts 最大累计认领次数，崩溃不退还次数
     * @return 认领成功返回 1；未到期、次数耗尽或竞争失败返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int claim(@Param("tenant") String tenant,
              @Param("flow") String flow,
              @Param("now") long now,
              @Param("lease") long lease,
              @Param("maxAttempts") int maxAttempts);

    /**
     * 最后一次认领宕机后也需进入人工处理状态，不永久滞留 PROCESSING。
     *
     * @param tenant      已验证的租户标识
     * @param flow        固定流程 UUID
     * @param now         当前 UTC Unix 毫秒
     * @param maxAttempts 最大累计认领次数，崩溃不退还次数
     * @return 转为 FAILED 返回 1；尚不满足耗尽条件返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int exhaust(@Param("tenant") String tenant,
                @Param("flow") String flow,
                @Param("now") long now,
                @Param("maxAttempts") int maxAttempts);

    /**
     * 有效认领才能确认完成；过期执行者不得确认。
     *
     * @param tenant  已验证的租户标识
     * @param flow    固定流程 UUID
     * @param version 当前有效认领版本
     * @param now     当前 UTC Unix 毫秒
     * @return 有效认领确认完成返回 1；认领失效或已过期返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int complete(@Param("tenant") String tenant,
                 @Param("flow") String flow,
                 @Param("version") long version,
                 @Param("now") long now);

    /**
     * 固定失败分类；异常文本、凭据和渠道不得落库。
     *
     * @param tenant  已验证的租户标识
     * @param flow    固定流程 UUID
     * @param version 当前有效认领版本
     * @param now     当前 UTC Unix 毫秒
     * @param next    下次允许重试的时间，UTC Unix 毫秒
     * @param status  固定目标状态 RETRY 或 FAILED
     * @param failure 固定失败分类，不得包含异常正文
     * @return 有效认领写入重试或失败状态返回 1；认领失效返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int fail(@Param("tenant") String tenant,
             @Param("flow") String flow,
             @Param("version") long version,
             @Param("now") long now,
             @Param("next") long next,
             @Param("status") String status,
             @Param("failure") String failure);
}

