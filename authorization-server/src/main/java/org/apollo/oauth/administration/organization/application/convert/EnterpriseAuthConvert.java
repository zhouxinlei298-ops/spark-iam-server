package org.apollo.oauth.administration.organization.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 企业认证信息 转换类
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Mapper
public interface EnterpriseAuthConvert {

    EnterpriseAuthConvert INSTANCE = Mappers.getMapper(EnterpriseAuthConvert.class);

    /**
     * enterpriseAuthDto转换为EnterpriseAuth
     *
     * @param enterpriseAuthDto 企业认证信息DTO对象
     * @return EnterpriseAuth
     */
    EnterpriseAuth convertEnterpriseAuth(EnterpriseAuthDTO enterpriseAuthDto);

    /**
     * enterpriseAuthSaveDto转换为EnterpriseAuth
     *
     * @param enterpriseAuthSaveDto 企业认证信息保存对象
     * @return EnterpriseAuth
     */
    EnterpriseAuth convertEnterpriseAuth(EnterpriseAuthSaveDTO enterpriseAuthSaveDto);

    /**
     * enterpriseAuthUpdateDto转换为EnterpriseAuth
     *
     * @param enterpriseAuthUpdateDto 企业认证信息更新对象
     * @return EnterpriseAuth
     */
    EnterpriseAuth convertEnterpriseAuth(EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto);

    /**
     * EnterpriseAuth转换为EnterpriseAuthVO
     *
     * @param enterpriseAuth 企业认证信息DTO对象
     * @return EnterpriseAuthVO
     */
    EnterpriseAuthVO convertEnterpriseAuthVo(EnterpriseAuth enterpriseAuth);

    /**
     * enterpriseAuth列表转换为EnterpriseAuthVO列表
     *
     * @param enterpriseAuthList 企业认证信息列表
     * @return List<EnterpriseAuthVO>
     */
    List<EnterpriseAuthVO> convertEnterpriseAuthVoList(List<EnterpriseAuth> enterpriseAuthList);

    /**
     * 企业认证信息分页对象转换为EnterpriseAuthVO分页对象
     *
     * @param enterpriseAuthPage 企业认证信息分页对象
     * @return Page<EnterpriseAuthVO>
     */
    Page<EnterpriseAuthVO> convertEnterpriseAuthVoPage(Page<EnterpriseAuth> enterpriseAuthPage);
}
