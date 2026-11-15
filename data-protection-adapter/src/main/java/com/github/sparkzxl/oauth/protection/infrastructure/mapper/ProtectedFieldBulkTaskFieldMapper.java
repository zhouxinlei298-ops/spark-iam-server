package com.github.sparkzxl.oauth.protection.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;

/**
 * <p>
 * 受保护字段批量任务字段进度 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ProtectedFieldBulkTaskFieldMapper extends BaseMapper<ProtectedFieldBulkTaskField> {

}
