package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationProtocolProfile;

/**
 * <p>
 * 按全局 appId 读取 profile，显式校验应用和租户归属
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Mapper
public interface ApplicationProtocolProfileMapper extends BaseMapper<ApplicationProtocolProfile> {
    /**
     * 读取有效应用的 profile 原始行。
     * @param appId 可信应用标识
     * @return 配置行或空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT p.id,p.tenant_id,p.app_id,p.protocol_profile,(p.enabled=1) AS enabled,p.profile_version, "
            + "(p.introspection_caller_trusted=1) AS introspection_caller_trusted, "
            + "(p.introspection_exposable=1) AS introspection_exposable "
            + "FROM sys_application_protocol_profile p JOIN sys_application a ON a.app_id=p.app_id "
            + "AND a.tenant_id=p.tenant_id WHERE a.is_delete=0 AND a.status=1 AND p.app_id=#{appId}")
    ApplicationProtocolProfile findForProtocol(@Param("appId") String appId);

    /**
     * 新应用同事务登记默认 profile，不覆盖已有登记。
     * @param id 雪花算法生成的主键
     * @param appId 已保存的应用标识
     * @param tenantId 已保存的应用所属租户
     * @param actor 已保存的应用创建人
     * @return 插入行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Insert("INSERT INTO sys_application_protocol_profile(id,app_id,tenant_id,protocol_profile,enabled,profile_version,created_by,updated_by) "
            + "VALUES(#{id},#{appId},#{tenantId},'apollo-projected',1,1,#{actor},#{actor})")
    int insertDefault(@Param("id") Long id, @Param("appId") String appId, @Param("tenantId") String tenantId, @Param("actor") Long actor);
    /**
     * 删除已删除应用的 profile。
     * @param appId 可信应用标识
     * @param tenantId 应用所属租户
     * @return 删除行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Delete("DELETE FROM sys_application_protocol_profile WHERE app_id=#{appId} AND tenant_id=#{tenantId}")
    int deleteForApplication(@Param("appId") String appId, @Param("tenantId") String tenantId);
    /** 按租户及版本原子更新内省登记，返回受影响行数。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_application_protocol_profile SET introspection_caller_trusted=#{trusted}, "
            + "introspection_exposable=#{exposable}, profile_version=profile_version+1, "
            + "updated_by=#{actor}, updated_at=CURRENT_TIMESTAMP "
            + "WHERE app_id=#{appId} AND tenant_id=#{tenantId} AND enabled=1 "
            + "AND profile_version=#{expectedVersion}")
    int saveIntrospectionScope(@Param("appId") String appId, @Param("tenantId") String tenantId,
            @Param("trusted") boolean trusted, @Param("exposable") boolean exposable,
            @Param("expectedVersion") long expectedVersion, @Param("actor") Long actor);
}

