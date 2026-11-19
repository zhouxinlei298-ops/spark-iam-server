package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;

/**
 * <p>
 * 租户信息 Mapper 接口
 * </p>
 *
 * <p>租户信息表是租户枚举本身：{@code tenant_info} 的主键即租户标识，任何按租户过滤
 * 的改写在语义上都是错的（「用租户过滤租户清单」循环依赖），离线工具（如
 * {@code FlowContentHashTool} 发版迁移轮的 {@code resolveTenants}）在无租户上下文
 * 下全表枚举时更会因租户插件拼出 {@code null} 条件而失败。因此接口级豁免租户改写；
 * 带租户键的方法（{@code countByTenantId} 等）以显式参数为可信查找键。</p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@InterceptorIgnore(tenantLine = "true")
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

    /**
     * 按目录占位原版本递增上传初始化版本。
     *
     * @param tenantId 经过认证或管理校验的租户标识
     * @param version  读取目录占位时获得的原版本号
     * @return 实际影响行数；返回 0 表示租户不存在或版本已并发变更
     */
    int advanceUploadInitializationVersion(@Param("tenantId") String tenantId, @Param("version") long version);
}
