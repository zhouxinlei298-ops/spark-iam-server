package com.github.sparkzxl.oauth.iam.telemetry.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * IAM统一可观测性事件 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Mapper
public interface IamObservabilityEventConvert {

    IamObservabilityEventConvert INSTANCE = Mappers.getMapper(IamObservabilityEventConvert.class);

    /**
     * iamObservabilityEventDto转换为IamObservabilityEvent
     *
     * @param iamObservabilityEventDto IAM统一可观测性事件DTO对象
     * @return IamObservabilityEvent
     */
    IamObservabilityEvent convertIamObservabilityEvent(IamObservabilityEventDTO iamObservabilityEventDto);

    /**
     * IamObservabilityEvent转换为IamObservabilityEventVO
     *
     * @param iamObservabilityEvent IAM统一可观测性事件DTO对象
     * @return IamObservabilityEventVO
     */
    IamObservabilityEventVO convertIamObservabilityEventVo(IamObservabilityEvent iamObservabilityEvent);

    /**
     * IAM统一可观测性事件分页对象转换为IamObservabilityEventVO分页对象
     *
     * @param iamObservabilityEventPage IAM统一可观测性事件分页对象
     * @return Page<IamObservabilityEventVO>
     */
    Page<IamObservabilityEventVO> convertIamObservabilityEventVoPage(Page<IamObservabilityEvent> iamObservabilityEventPage);
}
