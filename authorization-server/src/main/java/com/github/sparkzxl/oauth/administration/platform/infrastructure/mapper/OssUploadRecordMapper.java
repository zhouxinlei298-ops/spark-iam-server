package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;

/**
 * 附件记录 mapper类
 *
 * @author charles.zhou
 * @since 2020-05-24 12:38:05
 */
@Mapper
public interface OssUploadRecordMapper extends BaseMapper<OssUploadRecord> {

    /**
     * 统计配置关联的附件记录。
     *
     * @param configId 全局存储配置主键
     * @return 匹配条件的记录数量
     */
    @InterceptorIgnore(tenantLine = "true")
    Long countByConfigId(@Param("configId") Long configId);

    /**
     * 按归属读取清理时必须保留的最终对象。
     *
     * @param attachmentId   已登记附件主键
     * @param tenantId       经过认证的租户标识
     * @param ownerSubjectId 经过认证的归属主体
     * @return 最终对象名列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    List<String> findRegisteredObject(@Param("attachmentId") Long attachmentId,
                                      @Param("tenantId") String tenantId,
                                      @Param("ownerSubjectId") String ownerSubjectId);
}
