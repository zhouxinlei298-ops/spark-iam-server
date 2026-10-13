package org.apollo.oauth.protection.task.infrastructure.repository;

import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTaskField;
import org.apollo.oauth.protection.task.infrastructure.mapper.ProtectedFieldBulkTaskFieldMapper;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 受保护字段批量任务字段进度 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Repository
public class ProtectedFieldBulkTaskFieldRepositoryImpl extends ServiceImpl<ProtectedFieldBulkTaskFieldMapper, ProtectedFieldBulkTaskField> implements ProtectedFieldBulkTaskFieldRepository {

}
