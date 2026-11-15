package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;

/**
 * <p>
 * 应用附加验证策略 Mapper。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：策略查询显式绑定 tenant_id 与 app_id。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：附加验证策略评估发生在交互接口层与后台管理入口内，两者都在请求边界绑定一次
 * 租户，因此隐式条件与显式谓词同时生效；上下文与显式值不一致时命中 0 行，fail-closed（不会静默跳过附加验证）。
 * INSERT 语句已包含 tenant_id 列，拦截器按既定行为跳过重复注入。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Mapper
public interface ApplicationVerificationPolicyMapper extends BaseMapper<ApplicationVerificationPolicyEntity> {

    /**
     * 查询租户内唯一启用策略。
     *
     * @param tenantId 租户 ID
     * @param appId    应用 ID
     * @return 策略实体
     */
    @Select("SELECT * FROM sys_application_verification_policy WHERE tenant_id = #{tenantId} "
            + "AND app_id = #{appId} AND enabled = TRUE LIMIT 1")
    ApplicationVerificationPolicyEntity findActive(@Param("tenantId") String tenantId,
                                                   @Param("appId") String appId);

    /**
     * 查询租户内全部启用策略。
     *
     * <p>只按 tenant_id 过滤，用于租户级能力判定；同样受隐式租户条件约束，上下文不一致时命中 0 行。</p>
     *
     * @param tenantId 租户 ID
     * @return 启用策略列表
     */
    @Select("SELECT * FROM sys_application_verification_policy WHERE tenant_id = #{tenantId} AND enabled = TRUE")
    List<ApplicationVerificationPolicyEntity> listEnabled(@Param("tenantId") String tenantId);
}
