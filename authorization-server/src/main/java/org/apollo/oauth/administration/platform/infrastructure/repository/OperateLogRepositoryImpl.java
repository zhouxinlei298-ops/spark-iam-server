package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.OperateLogRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.OperateLog;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OperateLogMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 系统日志 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class OperateLogRepositoryImpl extends ServiceImpl<OperateLogMapper, OperateLog> implements OperateLogRepository {

}
