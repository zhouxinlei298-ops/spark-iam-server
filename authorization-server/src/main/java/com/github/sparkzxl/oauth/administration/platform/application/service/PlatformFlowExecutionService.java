package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;

/**
 * <p>
 * 平台Flow执行步骤 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
public interface PlatformFlowExecutionService {


    /**
     * 平台Flow执行步骤分页条件查询
     *
     * @param page                      分页入参
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO分页查询对象
     * @return Page<PlatformFlowExecutionVO>
     */
    Page<PlatformFlowExecutionVO> page(Page<PlatformFlowExecution> page, PlatformFlowExecutionDTO platformFlowExecutionDto);


    /**
     * 平台Flow执行步骤集合条件查询
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO查询对象
     * @return List<PlatformFlowExecutionVO>
     */
    List<PlatformFlowExecutionVO> list(PlatformFlowExecutionDTO platformFlowExecutionDto);


    /**
     * 根据id查询平台Flow执行步骤
     *
     * @param id id
     * @return PlatformFlowExecutionVO
     */
    PlatformFlowExecutionVO getById(Long id);

    /**
     * 新增平台Flow执行步骤
     *
     * @param platformFlowExecutionSaveDto 平台Flow执行步骤新增DTO
     * @return boolean
     */
    boolean save(PlatformFlowExecutionSaveDTO platformFlowExecutionSaveDto);


    /**
     * 修改平台Flow执行步骤
     *
     * @param platformFlowExecutionUpdateDto 平台Flow执行步骤修改DTO
     * @return boolean
     */
    boolean updateById(PlatformFlowExecutionUpdateDTO platformFlowExecutionUpdateDto);


    /**
     * 根据id删除平台Flow执行步骤
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
