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
     * 通过目录占位版本 CAS 仲裁同租户上传初始化。
     *
     * @param tenantId 经过认证或管理校验的租户标识
     * @return 锁定的租户主键，不存在时为空
     */
    @org.apache.ibatis.annotations.Options(useCache = false, flushCache = org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE)
    Long findUploadInitializationVersion(@Param("tenantId") String tenantId);

    /** 按目录占位原版本仲裁上传初始化事务。 */
    int advanceUploadInitializationVersion(@Param("tenantId") String tenantId, @Param("version") long version);
}
