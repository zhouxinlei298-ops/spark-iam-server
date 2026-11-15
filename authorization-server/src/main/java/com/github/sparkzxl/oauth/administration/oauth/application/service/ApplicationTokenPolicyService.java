package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationTokenPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationTokenPolicy;

/**
 * <p>
 * 应用令牌TTL覆盖策略 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationTokenPolicyService {


    /**
     * 应用令牌TTL覆盖策略分页条件查询
     *
     * @param page                       分页入参
     * @param applicationTokenPolicyDto 应用令牌TTL覆盖策略DTO分页查询对象
     * @return Page<ApplicationTokenPolicyVO>
     */
    Page<ApplicationTokenPolicyVO> page(Page<ApplicationTokenPolicy> page, ApplicationTokenPolicyDTO applicationTokenPolicyDto);


    /**
     * 应用令牌TTL覆盖策略集合条件查询
     *
     * @param applicationTokenPolicyDto 应用令牌TTL覆盖策略DTO查询对象
     * @return List<ApplicationTokenPolicyVO>
     */
    List<ApplicationTokenPolicyVO> list(ApplicationTokenPolicyDTO applicationTokenPolicyDto);


    /**
     * 根据id查询应用令牌TTL覆盖策略
     *
     * @param id id
     * @return ApplicationTokenPolicyVO
     */
    ApplicationTokenPolicyVO getById(Long id);

    /**
     * 新增应用令牌TTL覆盖策略
     *
     * @param applicationTokenPolicySaveDto 应用令牌TTL覆盖策略新增DTO
     * @return boolean
     */
    boolean save(ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto);


    /**
     * 修改应用令牌TTL覆盖策略
     *
     * @param applicationTokenPolicyUpdateDto 应用令牌TTL覆盖策略修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto);


    /**
     * 根据id删除应用令牌TTL覆盖策略
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
