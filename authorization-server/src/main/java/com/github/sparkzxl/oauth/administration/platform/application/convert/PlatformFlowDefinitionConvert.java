package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 平台Flow定义 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface PlatformFlowDefinitionConvert {

    PlatformFlowDefinitionConvert INSTANCE = Mappers.getMapper(PlatformFlowDefinitionConvert.class);

    /**
     * platformFlowDefinitionDto转换为PlatformFlowDefinition
     *
     * @param platformFlowDefinitionDto 平台Flow定义DTO对象
     * @return PlatformFlowDefinition
     */
    PlatformFlowDefinition convertPlatformFlowDefinition(PlatformFlowDefinitionDTO platformFlowDefinitionDto);

    /**
     * platformFlowDefinitionSaveDto转换为PlatformFlowDefinition
     *
     * @param platformFlowDefinitionSaveDto 平台Flow定义保存对象
     * @return PlatformFlowDefinition
     */
    PlatformFlowDefinition convertPlatformFlowDefinition(PlatformFlowDefinitionSaveDTO platformFlowDefinitionSaveDto);

    /**
     * platformFlowDefinitionUpdateDto转换为PlatformFlowDefinition
     *
     * @param platformFlowDefinitionUpdateDto 平台Flow定义更新对象
     * @return PlatformFlowDefinition
     */
    PlatformFlowDefinition convertPlatformFlowDefinition(PlatformFlowDefinitionUpdateDTO platformFlowDefinitionUpdateDto);

    /**
     * PlatformFlowDefinition转换为PlatformFlowDefinitionVO
     *
     * @param platformFlowDefinition 平台Flow定义DTO对象
     * @return PlatformFlowDefinitionVO
     */
    PlatformFlowDefinitionVO convertPlatformFlowDefinitionVo(PlatformFlowDefinition platformFlowDefinition);

    /**
     * platformFlowDefinition列表转换为PlatformFlowDefinitionVO列表
     *
     * @param platformFlowDefinitionList 平台Flow定义列表
     * @return List<PlatformFlowDefinitionVO>
     */
    List<PlatformFlowDefinitionVO> convertPlatformFlowDefinitionVoList(List<PlatformFlowDefinition> platformFlowDefinitionList);

    /**
     * 平台Flow定义分页对象转换为PlatformFlowDefinitionVO分页对象
     *
     * @param platformFlowDefinitionPage 平台Flow定义分页对象
     * @return Page<PlatformFlowDefinitionVO>
     */
    Page<PlatformFlowDefinitionVO> convertPlatformFlowDefinitionVoPage(Page<PlatformFlowDefinition> platformFlowDefinitionPage);
}
