package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageConfigQuery;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management.OssStorageConfigUpdateBO;

/**
 * OSS存储配置 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2026-10-06 15:28:24
 */
@Mapper
public interface OssStorageConfigMapper extends BaseMapper<OssStorageConfig> {

    /**
     * 按主键分页读取全局存储配置，分页与总数由分页插件处理。
     *
     * @param page  分页参数
     * @param query 存储配置查询条件
     * @return Page<OssStorageConfig>
     */
    Page<OssStorageConfig> findManagementPage(Page<OssStorageConfig> page,
                                              @Param("query") OssStorageConfigQuery query);

    /**
     * 按主键读取全局存储配置。
     *
     * @param configId 全局存储配置主键
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    @org.apache.ibatis.annotations.Options(useCache = false, flushCache = org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE)
    List<OssStorageConfig> findManagementById(@Param("configId") Long configId);

    /**
     * 以读取版本原子取得当前事务的配置修改权。
     *
     * @param configId 全局存储配置主键
     * @param version 读取到的原版本
     * @return 成功为1，冲突、耗尽或不存在为0
     */
    int advanceConfigurationVersion(@Param("configId") Long configId, @Param("version") long version);

    /**
     * 统计全局存储配置主键。
     *
     * @param configId 全局存储配置主键
     * @return 匹配条件的记录数量
     */
    Long countById(@Param("configId") Long configId);

    /**
     * 按旧版本更新配置，拒绝并发覆盖。
     *
     * @param bo 配置更新聚合参数
     * @return 实际影响行数；条件更新返回0表示版本不匹配
     */
    int updateConfigurationVersion(@Param("bo") OssStorageConfigUpdateBO bo);

    /**
     * 按版本删除尚未引用的配置。
     *
     * @param configId 全局存储配置主键
     * @param version  预期的乐观锁版本
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int deleteConfigurationVersion(@Param("configId") Long configId, @Param("version") Long version);

}
