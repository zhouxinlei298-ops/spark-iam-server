package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * Flow事件outbox 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Mapper
public interface FlowEventOutboxConvert {

    FlowEventOutboxConvert INSTANCE = Mappers.getMapper(FlowEventOutboxConvert.class);

    /**
     * flowEventOutboxDto转换为FlowEventOutbox
     *
     * @param flowEventOutboxDto Flow事件outboxDTO对象
     * @return FlowEventOutbox
     */
    FlowEventOutbox convertFlowEventOutbox(FlowEventOutboxDTO flowEventOutboxDto);

    /**
     * flowEventOutboxSaveDto转换为FlowEventOutbox
     *
     * @param flowEventOutboxSaveDto Flow事件outbox保存对象
     * @return FlowEventOutbox
     */
    FlowEventOutbox convertFlowEventOutbox(FlowEventOutboxSaveDTO flowEventOutboxSaveDto);

    /**
     * flowEventOutboxUpdateDto转换为FlowEventOutbox
     *
     * @param flowEventOutboxUpdateDto Flow事件outbox更新对象
     * @return FlowEventOutbox
     */
    FlowEventOutbox convertFlowEventOutbox(FlowEventOutboxUpdateDTO flowEventOutboxUpdateDto);

    /**
     * FlowEventOutbox转换为FlowEventOutboxVO
     *
     * @param flowEventOutbox Flow事件outboxDTO对象
     * @return FlowEventOutboxVO
     */
    FlowEventOutboxVO convertFlowEventOutboxVo(FlowEventOutbox flowEventOutbox);

    /**
     * flowEventOutbox列表转换为FlowEventOutboxVO列表
     *
     * @param flowEventOutboxList Flow事件outbox列表
     * @return List<FlowEventOutboxVO>
     */
    List<FlowEventOutboxVO> convertFlowEventOutboxVoList(List<FlowEventOutbox> flowEventOutboxList);

    /**
     * Flow事件outbox分页对象转换为FlowEventOutboxVO分页对象
     *
     * @param flowEventOutboxPage Flow事件outbox分页对象
     * @return Page<FlowEventOutboxVO>
     */
    Page<FlowEventOutboxVO> convertFlowEventOutboxVoPage(Page<FlowEventOutbox> flowEventOutboxPage);
}
