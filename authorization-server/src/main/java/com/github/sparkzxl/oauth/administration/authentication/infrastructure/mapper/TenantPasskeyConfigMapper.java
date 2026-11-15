package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;

/**
 * <p>
 * 租户PasskeyRP配置 Mapper
 * </p>
 * <p>
 * RP 解析在登录与附加验证链路中按显式租户读取，跨租户上下文不可靠，因此查询显式关闭隐式租户条件，
 * 由调用方限定 {@code tenant_id}。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Mapper
public interface TenantPasskeyConfigMapper extends BaseMapper<TenantPasskeyConfig> {

    /**
     * 按租户查询 Passkey RP 配置行
     *
     * @param tenantId 租户 ID
     * @return 配置行；不存在时返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_passkey_config WHERE tenant_id = #{tenantId}")
    TenantPasskeyConfig selectByTenantId(@Param("tenantId") String tenantId);
}
