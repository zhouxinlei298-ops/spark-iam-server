package org.apollo.oauth.administration.application.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientSecret;

/**
 * <p>
 * 应用客户端密钥轮换配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientSecretMapper extends BaseMapper<ApplicationClientSecret> {

    /**
     * 查询Usable应用ID协议列表。
     *
     * @param appId 应用ID
     * @param now   now参数
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, tenant_id, app_id, secret_hash, secret_hint, status, expires_at, issued_at "
            + "FROM sys_application_client_secret WHERE app_id = #{appId} "
            + "AND status IN ('ACTIVE', 'RETIRING') AND (expires_at IS NULL OR expires_at > #{now})")
    List<ApplicationClientSecret> listUsableByAppIdForProtocol(@Param("appId") String appId,
                                                               @Param("now") LocalDateTime now);

}
