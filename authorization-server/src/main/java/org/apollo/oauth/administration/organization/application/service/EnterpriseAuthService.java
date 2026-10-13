package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;

/**
 * <p>
 * 企业认证信息 服务类
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
public interface EnterpriseAuthService {


    /**
     * 企业认证信息分页条件查询
     *
     * @param page               分页入参
     * @param enterpriseAuthDto: 企业认证信息DTO分页查询对象
     * @return Page<EnterpriseAuthVO>
     */
    Page<EnterpriseAuthVO> page(Page<EnterpriseAuth> page, EnterpriseAuthDTO enterpriseAuthDto);


    /**
     * 企业认证信息集合条件查询
     *
     * @param enterpriseAuthDto: 企业认证信息DTO查询对象
     * @return List<EnterpriseAuthVO>
     */
    List<EnterpriseAuthVO> list(EnterpriseAuthDTO enterpriseAuthDto);


    /**
     * 根据id查询企业认证信息
     *
     * @param id id
     * @return EnterpriseAuthVO
     */
    EnterpriseAuthVO getById(Long id);

    /**
     * 新增企业认证信息
     *
     * @param enterpriseAuthSaveDto 企业认证信息新增DTO
     * @return boolean
     */
    boolean save(EnterpriseAuthSaveDTO enterpriseAuthSaveDto);


    /**
     * 修改企业认证信息
     *
     * @param enterpriseAuthUpdateDto 企业认证信息修改DTO
     * @return boolean
     */
    boolean updateById(EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto);


    /**
     * 根据id删除企业认证信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 根据userId查询企业认证信息
     *
     * @param userId 用户id
     * @return EnterpriseAuthVO
     */
    EnterpriseAuthVO getByUserId(Long userId);

    /**
     * 根据统一社会信用代码查询企业认证信息
     *
     * @param socialCode 统一社会信用代码
     * @return EnterpriseAuthVO
     */
    EnterpriseAuthVO getBySocialCode(String socialCode);

    /**
     * 根据统一社会信用代码查询企业认证信息
     *
     * @param socialCode 统一社会信用代码
     * @return EnterpriseAuthVO
     */
    List<EnterpriseAuthVO> getEnterpriseAuthListBySocialCode(String socialCode);

    /**
     * 根据userId查询企业认证信息
     *
     * @param userId userId
     * @return EnterpriseAuthVO
     */
    List<EnterpriseAuthVO> getEnterpriseAuthListByUserId(Long userId);
}
