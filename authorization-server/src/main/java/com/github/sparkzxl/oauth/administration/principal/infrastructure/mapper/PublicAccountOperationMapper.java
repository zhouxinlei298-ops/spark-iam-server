package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicAccountOperation;


/**
 * 公开账号操作记录专用 Mapper；每条语句显式绑定可信租户与完整联合键。
 * 全部语句采用 MySQL/PostgreSQL/KingbaseES 共同支持的通用 SQL，不按数据库产品分支；
 * 接口不暴露通用单主键或任意条件 CRUD。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Mapper
public interface PublicAccountOperationMapper {
    /**
     * 首次预留固定证明及截止时间；并发冲突以重复键异常失败，由调用方仲裁，绝不覆盖原绑定。
     *
     * @param command  已获流程授权且固定请求比较材料的操作绑定
     * @param salt     固定随机盐的 Base64 编码
     * @param verifier 固定请求比较值的 Base64 编码
     * @param now      当前 UTC Unix 毫秒
     */
    @InterceptorIgnore(tenantLine = "true")
    void reserve(@Param("command") PublicAccountOperationCommand command,
                 @Param("salt") String salt,
                 @Param("verifier") String verifier,
                 @Param("now") long now);

    /**
     * 读取操作快照；后续版本 CAS 在同一业务事务执行，继承事务剩余超时。
     *
     * @param tenant  已验证的租户标识
     * @param purpose 固定入口用途
     * @param flowId  固定流程 UUID
     * @return 固定证明及原版本操作快照；不存在时返回 null
     */
    @InterceptorIgnore(tenantLine = "true")
    @org.apache.ibatis.annotations.Options(useCache = false, flushCache = org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE)
    PublicAccountOperation findOperation(@Param("tenant") String tenant,
                                           @Param("purpose") String purpose,
                                           @Param("flowId") String flowId);

    /**
     * 仅允许 PENDING 原版本通过 CAS 向前推进。
     *
     * @param command  已获流程授权且固定请求比较材料的操作绑定
     * @param previous 快照中的原执行版本
     * @param next     下一执行版本
     * @param now      当前 UTC Unix 毫秒
     * @return 推进成功返回 1；状态或版本不匹配返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int advance(@Param("command") PublicAccountOperationCommand command,
                @Param("previous") long previous,
                @Param("next") long next,
                @Param("now") long now);

    /**
     * 与业务写入同事务提交最小结果。
     *
     * @param command 已获流程授权且固定请求比较材料的操作绑定
     * @param version 本事务通过 CAS 取得的执行版本
     * @param result  待随业务变更一起提交的最小结果
     * @param now     当前 UTC Unix 毫秒
     * @return 结果提交成功返回 1；状态或版本不匹配返回 0
     */
    @InterceptorIgnore(tenantLine = "true")
    int finish(@Param("command") PublicAccountOperationCommand command,
               @Param("version") long version,
               @Param("result") PublicAccountOperationResult result,
               @Param("now") long now);

    /**
     * 只读取尚未过期的已提交结果，不返回证明材料。
     *
     * @param tenant  已验证的租户标识
     * @param purpose 固定入口用途
     * @param flowId  固定流程 UUID
     * @param now     当前 UTC Unix 毫秒
     * @return 尚未过期的已提交结果投影；无匹配时返回 null
     */
    @InterceptorIgnore(tenantLine = "true")
    PublicAccountOperation selectCompleted(@Param("tenant") String tenant,
                                          @Param("purpose") String purpose,
                                          @Param("flowId") String flowId,
                                          @Param("now") long now);
}
