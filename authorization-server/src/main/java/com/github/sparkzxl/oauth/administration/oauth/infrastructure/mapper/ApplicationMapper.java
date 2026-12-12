package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;

/**
 * <p>
 * 应用信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Mapper
public interface ApplicationMapper extends BaseMapper<Application> {

    /**
     * 统计全局应用 ID 占用数量。
     *
     * @param appId 应用 ID
     * @return 匹配数量；已删除应用仍保留标识，显式忽略租户过滤
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COUNT(*) FROM sys_application WHERE app_id = #{appId}")
    long countByAppIdGlobally(@Param("appId") String appId);

    /**
     * 查询（按应用ID）。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, app_id, app_secret, app_name, app_url, icon, app_type, describe_, " +
            "status, is_delete, created_by, created_at, updated_by, updated_at, tenant_id " +
            "FROM sys_application WHERE is_delete = 0 AND app_id =  #{appId}")
    Application selectByAppId(@Param("appId") String appId);

    /**
     * 写入客户端密钥明文镜像（ADR-0018）：`app_secret` 只服务详情页展示与附件下载，不参与认证。
     *
     * <p>WHERE 以主键与全局唯一的应用标识为可信键，租户归属已由应用层校验，因此忽略隐式租户条件；
     * 不触碰应用资料的审计字段（{@code updated_by/updated_at} 仍表示应用资料的最后修改，
     * 密钥写操作的审计由操作日志与敏感操作记录承担）。</p>
     *
     * @param id        应用主键
     * @param appId     应用ID
     * @param appSecret 当前有效客户端密钥明文（非空；清空镜像走
     *                  {@link #clearSecretMirror(Long, String)}，不依赖空参数绑定）
     * @return 受影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_application SET app_secret = #{appSecret} "
            + "WHERE id = #{id} AND app_id = #{appId} AND is_delete = 0")
    int updateSecretMirror(@Param("id") Long id,
                           @Param("appId") String appId,
                           @Param("appSecret") String appSecret);

    /**
     * 清空客户端密钥明文镜像（ADR-0018）：应用已无当前有效密钥，或镜像与哈希行对不上时调用。
     *
     * @param id    应用主键
     * @param appId 应用ID
     * @return 受影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_application SET app_secret = NULL WHERE id = #{id} AND app_id = #{appId} AND is_delete = 0")
    int clearSecretMirror(@Param("id") Long id, @Param("appId") String appId);
}
