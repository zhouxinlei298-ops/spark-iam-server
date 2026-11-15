package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 平台Flow执行步骤 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface PlatformFlowExecutionConvert {

    PlatformFlowExecutionConvert INSTANCE = Mappers.getMapper(PlatformFlowExecutionConvert.class);

    /**
     * platformFlowExecutionDto转换为PlatformFlowExecution
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @return PlatformFlowExecution
     */
    PlatformFlowExecution convertPlatformFlowExecution(PlatformFlowExecutionDTO platformFlowExecutionDto);

    /**
     * platformFlowExecutionSaveDto转换为PlatformFlowExecution
     *
     * @param platformFlowExecutionSaveDto 平台Flow执行步骤保存对象
     * @return PlatformFlowExecution
     */
    PlatformFlowExecution convertPlatformFlowExecution(PlatformFlowExecutionSaveDTO platformFlowExecutionSaveDto);

    /**
     * platformFlowExecutionUpdateDto转换为PlatformFlowExecution
     *
     * @param platformFlowExecutionUpdateDto 平台Flow执行步骤更新对象
     * @return PlatformFlowExecution
     */
    PlatformFlowExecution convertPlatformFlowExecution(PlatformFlowExecutionUpdateDTO platformFlowExecutionUpdateDto);

    /**
     * PlatformFlowExecution转换为PlatformFlowExecutionVO
     *
     * @param platformFlowExecution 平台Flow执行步骤DTO对象
     * @return PlatformFlowExecutionVO
     */
    PlatformFlowExecutionVO convertPlatformFlowExecutionVo(PlatformFlowExecution platformFlowExecution);

    /**
     * platformFlowExecution列表转换为PlatformFlowExecutionVO列表
     *
     * @param platformFlowExecutionList 平台Flow执行步骤列表
     * @return List<PlatformFlowExecutionVO>
     */
    List<PlatformFlowExecutionVO> convertPlatformFlowExecutionVoList(List<PlatformFlowExecution> platformFlowExecutionList);

    /**
     * 平台Flow执行步骤分页对象转换为PlatformFlowExecutionVO分页对象
     *
     * @param platformFlowExecutionPage 平台Flow执行步骤分页对象
     * @return Page<PlatformFlowExecutionVO>
     */
    Page<PlatformFlowExecutionVO> convertPlatformFlowExecutionVoPage(Page<PlatformFlowExecution> platformFlowExecutionPage);
}
