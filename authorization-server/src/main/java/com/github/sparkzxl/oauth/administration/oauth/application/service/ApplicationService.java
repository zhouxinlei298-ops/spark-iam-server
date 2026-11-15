package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;

/**
 * <p>
 * 应用信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
public interface ApplicationService {


    /**
     * 应用分页条件查询
     *
     * @param page            分页入参
     * @param applicationDto 应用DTO分页查询对象
     * @return Page<ApplicationVO>
     */
    Page<ApplicationVO> page(Page<Application> page, ApplicationDTO applicationDto);


    /**
     * 应用集合条件查询
     *
     * @param applicationDto 应用DTO查询对象
     * @return List<ApplicationVO>
     */
    List<ApplicationVO> list(ApplicationDTO applicationDto);


    /**
     * 根据id查询应用
     *
     * @param id id
     * @return ApplicationVO
     */
    ApplicationVO getById(Long id);

    /**
     * 根据应用ID查询应用
     *
     * @param appId 应用ID
     * @return ApplicationVO
     */
    ApplicationVO getByAppId(String appId);

    /**
     * 新增应用
     *
     * @param applicationSaveDto 应用新增DTO
     * @return boolean
     */
    boolean save(ApplicationSaveDTO applicationSaveDto);


    /**
     * 修改应用
     *
     * @param applicationUpdateDto 应用修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationUpdateDTO applicationUpdateDto);


    /**
     * 根据id删除应用
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);
}
