package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;

/**
 * <p>
 * 平台Flow定义 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
public interface PlatformFlowDefinitionService {


    /**
     * 平台Flow定义分页条件查询
     *
     * @param page                       分页入参
     * @param platformFlowDefinitionDto 平台Flow定义DTO分页查询对象
     * @return Page<PlatformFlowDefinitionVO>
     */
    Page<PlatformFlowDefinitionVO> page(Page<PlatformFlowDefinition> page, PlatformFlowDefinitionDTO platformFlowDefinitionDto);


    /**
     * 平台Flow定义集合条件查询
     *
     * @param platformFlowDefinitionDto 平台Flow定义DTO查询对象
     * @return List<PlatformFlowDefinitionVO>
     */
    List<PlatformFlowDefinitionVO> list(PlatformFlowDefinitionDTO platformFlowDefinitionDto);


    /**
     * 根据id查询平台Flow定义
     *
     * @param id id
     * @return PlatformFlowDefinitionVO
     */
    PlatformFlowDefinitionVO getById(Long id);

    /**
     * 新增平台Flow定义
     *
     * @param platformFlowDefinitionSaveDto 平台Flow定义新增DTO
     * @return boolean
     */
    boolean save(PlatformFlowDefinitionSaveDTO platformFlowDefinitionSaveDto);


    /**
     * 修改平台Flow定义
     *
     * @param platformFlowDefinitionUpdateDto 平台Flow定义修改DTO
     * @return boolean
     */
    boolean updateById(PlatformFlowDefinitionUpdateDTO platformFlowDefinitionUpdateDto);


    /**
     * 根据id删除平台Flow定义
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
