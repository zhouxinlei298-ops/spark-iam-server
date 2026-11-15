package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Parameter;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 系统参数 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface ParameterConvert {

    ParameterConvert INSTANCE = Mappers.getMapper(ParameterConvert.class);

    /**
     * parameterDto转换为Parameter
     *
     * @param parameterDto 系统参数DTO对象
     * @return Parameter
     */
    Parameter convertParameter(ParameterDTO parameterDto);

    /**
     * parameterSaveDto转换为Parameter
     *
     * @param parameterSaveDto 系统参数保存对象
     * @return Parameter
     */
    Parameter convertParameter(ParameterSaveDTO parameterSaveDto);

    /**
     * parameterUpdateDto转换为Parameter
     *
     * @param parameterUpdateDto 系统参数更新对象
     * @return Parameter
     */
    Parameter convertParameter(ParameterUpdateDTO parameterUpdateDto);

    /**
     * Parameter转换为ParameterVO
     *
     * @param parameter 系统参数DTO对象
     * @return ParameterVO
     */
    ParameterVO convertParameterVo(Parameter parameter);

    /**
     * parameter列表转换为ParameterVO列表
     *
     * @param parameterList 系统参数列表
     * @return List<ParameterVO>
     */
    List<ParameterVO> convertParameterVoList(List<Parameter> parameterList);

    /**
     * 系统参数分页对象转换为ParameterVO分页对象
     *
     * @param page 系统参数分页对象
     * @return Page<ParameterVO>
     */
    Page<ParameterVO> convertParameterVoPage(Page<Parameter> page);
}
