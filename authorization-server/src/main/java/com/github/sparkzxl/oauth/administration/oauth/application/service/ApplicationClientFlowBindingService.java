package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;

/**
 * <p>
 * 客户端Flow绑定 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
public interface ApplicationClientFlowBindingService {


    /**
     * 客户端Flow绑定分页条件查询
     *
     * @param page                             分页入参
     * @param applicationClientFlowBindingDto 客户端Flow绑定DTO分页查询对象
     * @return Page<ApplicationClientFlowBindingVO>
     */
    Page<ApplicationClientFlowBindingVO> page(Page<ApplicationClientFlowBinding> page, ApplicationClientFlowBindingDTO applicationClientFlowBindingDto);


    /**
     * 客户端Flow绑定集合条件查询
     *
     * @param applicationClientFlowBindingDto 客户端Flow绑定DTO查询对象
     * @return List<ApplicationClientFlowBindingVO>
     */
    List<ApplicationClientFlowBindingVO> list(ApplicationClientFlowBindingDTO applicationClientFlowBindingDto);


    /**
     * 根据id查询客户端Flow绑定
     *
     * @param id id
     * @return ApplicationClientFlowBindingVO
     */
    ApplicationClientFlowBindingVO getById(Long id);

    /**
     * 新增客户端Flow绑定
     *
     * @param applicationClientFlowBindingSaveDto 客户端Flow绑定新增DTO
     * @return boolean
     */
    boolean save(ApplicationClientFlowBindingSaveDTO applicationClientFlowBindingSaveDto);


    /**
     * 修改客户端Flow绑定
     *
     * @param applicationClientFlowBindingUpdateDto 客户端Flow绑定修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationClientFlowBindingUpdateDTO applicationClientFlowBindingUpdateDto);


    /**
     * 根据id删除客户端Flow绑定
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
