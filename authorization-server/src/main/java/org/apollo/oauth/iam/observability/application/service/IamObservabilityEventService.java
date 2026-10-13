package org.apollo.oauth.iam.observability.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apollo.oauth.iam.observability.application.model.IamObservabilityEventDTO;
import org.apollo.oauth.iam.observability.application.model.IamObservabilityEventVO;
import org.apollo.oauth.iam.observability.infrastructure.entity.IamObservabilityEvent;

/**
 * <p>
 * IAM统一可观测性事件 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
public interface IamObservabilityEventService {


    /**
     * IAM统一可观测性事件分页条件查询
     *
     * @param page                      分页入参
     * @param iamObservabilityEventDto: IAM统一可观测性事件DTO分页查询对象
     * @return Page<IamObservabilityEventVO>
     */
    Page<IamObservabilityEventVO> page(Page<IamObservabilityEvent> page, IamObservabilityEventDTO iamObservabilityEventDto);


    /**
     * 根据id查询IAM统一可观测性事件
     *
     * @param id id
     * @return IamObservabilityEventVO
     */
    IamObservabilityEventVO getById(Long id);

}
