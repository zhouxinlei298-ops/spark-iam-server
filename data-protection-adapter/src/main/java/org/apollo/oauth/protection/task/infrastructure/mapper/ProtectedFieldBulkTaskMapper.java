package org.apollo.oauth.protection.task.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 受保护字段批量治理任务 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ProtectedFieldBulkTaskMapper extends BaseMapper<ProtectedFieldBulkTask> {

}
