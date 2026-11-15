package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;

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
     * @param iamObservabilityEventDto IAM统一可观测性事件DTO分页查询对象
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
