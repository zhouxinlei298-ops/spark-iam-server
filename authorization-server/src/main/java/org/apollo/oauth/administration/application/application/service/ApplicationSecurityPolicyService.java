package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicySaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyVO;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationSecurityPolicy;

/**
 * <p>
 * 应用安全策略 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationSecurityPolicyService {


    /**
     * 应用安全策略分页条件查询
     *
     * @param page                          分页入参
     * @param applicationSecurityPolicyDto: 应用安全策略DTO分页查询对象
     * @return Page<ApplicationSecurityPolicyVO>
     */
    Page<ApplicationSecurityPolicyVO> page(Page<ApplicationSecurityPolicy> page, ApplicationSecurityPolicyDTO applicationSecurityPolicyDto);


    /**
     * 应用安全策略集合条件查询
     *
     * @param applicationSecurityPolicyDto: 应用安全策略DTO查询对象
     * @return List<ApplicationSecurityPolicyVO>
     */
    List<ApplicationSecurityPolicyVO> list(ApplicationSecurityPolicyDTO applicationSecurityPolicyDto);


    /**
     * 根据id查询应用安全策略
     *
     * @param id id
     * @return ApplicationSecurityPolicyVO
     */
    ApplicationSecurityPolicyVO getById(Long id);

    /**
     * 新增应用安全策略
     *
     * @param applicationSecurityPolicySaveDto 应用安全策略新增DTO
     * @return boolean
     */
    boolean save(ApplicationSecurityPolicySaveDTO applicationSecurityPolicySaveDto);


    /**
     * 修改应用安全策略
     *
     * @param applicationSecurityPolicyUpdateDto 应用安全策略修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationSecurityPolicyUpdateDTO applicationSecurityPolicyUpdateDto);


    /**
     * 根据id删除应用安全策略
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 解锁。
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean unlock(String appId);

}
