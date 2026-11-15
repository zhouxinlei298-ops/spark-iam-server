package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ParameterVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Parameter;

/**
 * <p>
 * 系统参数 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface ParameterService {


    /**
     * 系统参数分页条件查询
     *
     * @param page          分页入参
     * @param parameterDto 系统参数DTO分页查询对象
     * @return Page<ParameterVO>
     */
    Page<ParameterVO> page(Page<Parameter> page, ParameterDTO parameterDto);


    /**
     * 系统参数集合条件查询
     *
     * @param parameterDto 系统参数DTO查询对象
     * @return List<ParameterVO>
     */
    List<ParameterVO> list(ParameterDTO parameterDto);


    /**
     * 根据id查询系统参数
     *
     * @param id id
     * @return ParameterVO
     */
    ParameterVO getById(Long id);

    /**
     * 新增系统参数
     *
     * @param parameterSaveDto 系统参数新增DTO
     * @return boolean
     */
    boolean save(ParameterSaveDTO parameterSaveDto);


    /**
     * 修改系统参数
     *
     * @param parameterUpdateDto 系统参数修改DTO
     * @return boolean
     */
    boolean updateById(ParameterUpdateDTO parameterUpdateDto);


    /**
     * 根据id删除系统参数
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);

}
