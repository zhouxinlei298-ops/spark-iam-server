package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;

/**
 * <p>
 * 应用客户端策略配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationClientPolicyService {


    /**
     * 应用客户端策略配置分页条件查询
     *
     * @param page                        分页入参
     * @param applicationClientPolicyDto 应用客户端策略配置DTO分页查询对象
     * @return Page<ApplicationClientPolicyVO>
     */
    Page<ApplicationClientPolicyVO> page(Page<ApplicationClientPolicy> page, ApplicationClientPolicyDTO applicationClientPolicyDto);


    /**
     * 应用客户端策略配置集合条件查询
     *
     * @param applicationClientPolicyDto 应用客户端策略配置DTO查询对象
     * @return List<ApplicationClientPolicyVO>
     */
    List<ApplicationClientPolicyVO> list(ApplicationClientPolicyDTO applicationClientPolicyDto);


    /**
     * 根据id查询应用客户端策略配置
     *
     * @param id id
     * @return ApplicationClientPolicyVO
     */
    ApplicationClientPolicyVO getById(Long id);

    /**
     * 新增应用客户端策略配置
     *
     * @param applicationClientPolicySaveDto 应用客户端策略配置新增DTO
     * @return boolean
     */
    boolean save(ApplicationClientPolicySaveDTO applicationClientPolicySaveDto);


    /**
     * 修改应用客户端策略配置
     *
     * @param applicationClientPolicyUpdateDto 应用客户端策略配置修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto);


    /**
     * 根据id删除应用客户端策略配置
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
