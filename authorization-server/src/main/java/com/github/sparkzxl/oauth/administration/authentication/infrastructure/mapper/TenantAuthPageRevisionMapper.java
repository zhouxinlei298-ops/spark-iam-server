package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;

/**
 * <p>
 * 租户认证页品牌版本 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Mapper
public interface TenantAuthPageRevisionMapper extends BaseMapper<TenantAuthPageRevision> {

    /**
     * 公开认证页没有 Apollo Tenant Context，必须按显式可信租户键查询。
     *
     * @param tenantId 租户 ID
     * @param version  发布版本
     * @return 不可变发布快照
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_auth_page_revision WHERE tenant_id = #{tenantId} AND version = #{version}")
    TenantAuthPageRevision selectByTenantIdAndVersion(@Param("tenantId") String tenantId,
                                                      @Param("version") Integer version);

    /**
     * 查询租户发布历史。
     *
     * @param tenantId 租户 ID
     * @return 按版本倒序的发布历史
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM tenant_auth_page_revision WHERE tenant_id = #{tenantId} ORDER BY version DESC")
    List<TenantAuthPageRevision> listByTenantId(@Param("tenantId") String tenantId);

    /**
     * 查询租户下一个发布版本。
     *
     * @param tenantId 租户 ID
     * @return 当前最大版本加一
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COALESCE(MAX(version), 0) + 1 FROM tenant_auth_page_revision WHERE tenant_id = #{tenantId}")
    int selectNextVersion(@Param("tenantId") String tenantId);
}
