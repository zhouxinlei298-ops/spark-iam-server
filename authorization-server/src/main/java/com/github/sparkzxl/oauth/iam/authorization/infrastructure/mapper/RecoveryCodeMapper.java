package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.RecoveryCodeEntity;

/**
 * <p>
 * 恢复码 Mapper，消费必须是原子一次性转换。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：消费、撤销与计数均显式绑定 tenant_id 与 user_id。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：恢复码校验只在交互接口层与后台管理入口发生，两者都在请求边界绑定一次租户；
 * INSERT 语句已包含 tenant_id 列，拦截器按既定行为跳过重复注入。隐式条件与显式谓词不一致时命中 0 行，fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Mapper
public interface RecoveryCodeMapper extends BaseMapper<RecoveryCodeEntity> {

    /**
     * 原子消费租户内用户激活恢复码。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param codeHash 恢复码哈希
     * @param now      应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_recovery_code SET status = 'USED', used_at = #{now} "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND code_hash = #{codeHash} "
            + "AND status = 'ACTIVE'")
    int consumeActive(@Param("tenantId") String tenantId, @Param("userId") Long userId,
                      @Param("codeHash") String codeHash, @Param("now") LocalDateTime now);

    /**
     * 原子撤销用户当前全部未使用的恢复码。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 影响行数
     */
    @Update("UPDATE sys_recovery_code SET status = 'DISABLED' "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND status = 'ACTIVE'")
    int disableActive(@Param("tenantId") String tenantId, @Param("userId") Long userId);

    /**
     * 统计用户当前未使用的恢复码数量。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 未使用的恢复码数量
     */
    @Select("SELECT COUNT(1) FROM sys_recovery_code "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND status = 'ACTIVE'")
    int countActive(@Param("tenantId") String tenantId, @Param("userId") Long userId);
}
