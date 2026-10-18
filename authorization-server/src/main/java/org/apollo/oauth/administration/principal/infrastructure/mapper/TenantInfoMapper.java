package org.apollo.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apollo.oauth.administration.principal.infrastructure.entity.TenantInfo;

/**
 * <p>
 * 租户信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Mapper
public interface TenantInfoMapper extends BaseMapper<TenantInfo> {

    /**
     * 统计指定租户主键的目录记录。
     *
     * @param tenantId 经过校验的租户标识
     * @return 匹配条件的记录数量
     */
    Long countByTenantId(@Param("tenantId") String tenantId);

    /**
     * 锁定指定租户目录行，串行化同租户上传初始化。
     *
     * @param tenantId 经过认证或管理校验的租户标识
     * @return 锁定的租户主键，不存在时为空
     */
    List<String> lockByTenantId(@Param("tenantId") String tenantId);
}
