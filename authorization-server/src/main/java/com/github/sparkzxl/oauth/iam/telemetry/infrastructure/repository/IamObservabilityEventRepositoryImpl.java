package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper.IamObservabilityEventMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * IAM统一可观测性事件 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Repository
public class IamObservabilityEventRepositoryImpl extends ServiceImpl<IamObservabilityEventMapper, IamObservabilityEvent> implements IamObservabilityEventRepository {

}
