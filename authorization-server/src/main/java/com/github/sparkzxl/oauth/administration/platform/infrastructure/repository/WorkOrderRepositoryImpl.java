package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.WorkOrder;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.WorkOrderMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 工单 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Repository
public class WorkOrderRepositoryImpl extends ServiceImpl<WorkOrderMapper, WorkOrder> implements WorkOrderRepository {

}
