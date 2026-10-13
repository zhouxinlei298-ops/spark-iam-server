package org.apollo.oauth.protection.task.infrastructure.repository;

import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import org.apollo.oauth.protection.task.infrastructure.mapper.ProtectedFieldBulkTaskMapper;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskRepository;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 受保护字段批量治理任务 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Repository
public class ProtectedFieldBulkTaskRepositoryImpl extends ServiceImpl<ProtectedFieldBulkTaskMapper, ProtectedFieldBulkTask> implements ProtectedFieldBulkTaskRepository {

}
