package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventOutboxVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;

/**
 * <p>
 * Flow事件outbox 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
public interface FlowEventOutboxService {


    /**
     * Flow事件outbox分页条件查询
     *
     * @param page                分页入参
     * @param flowEventOutboxDto Flow事件outboxDTO分页查询对象
     * @return Page<FlowEventOutboxVO>
     */
    Page<FlowEventOutboxVO> page(Page<FlowEventOutbox> page, FlowEventOutboxDTO flowEventOutboxDto);


    /**
     * Flow事件outbox集合条件查询
     *
     * @param flowEventOutboxDto Flow事件outboxDTO查询对象
     * @return List<FlowEventOutboxVO>
     */
    List<FlowEventOutboxVO> list(FlowEventOutboxDTO flowEventOutboxDto);


    /**
     * 根据id查询Flow事件outbox
     *
     * @param id id
     * @return FlowEventOutboxVO
     */
    FlowEventOutboxVO getById(Long id);

    /**
     * 新增Flow事件outbox
     *
     * @param flowEventOutboxSaveDto Flow事件outbox新增DTO
     * @return boolean
     */
    boolean save(FlowEventOutboxSaveDTO flowEventOutboxSaveDto);


    /**
     * 修改Flow事件outbox
     *
     * @param flowEventOutboxUpdateDto Flow事件outbox修改DTO
     * @return boolean
     */
    boolean updateById(FlowEventOutboxUpdateDTO flowEventOutboxUpdateDto);


    /**
     * 根据id删除Flow事件outbox
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
