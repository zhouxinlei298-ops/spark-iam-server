package org.apollo.oauth.administration.organization.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAndQualificationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 企业信息表 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Mapper
public interface EnterpriseConvert {

    EnterpriseConvert INSTANCE = Mappers.getMapper(EnterpriseConvert.class);

    /**
     * enterpriseDto转换为Enterprise
     *
     * @param enterpriseDto 企业信息表DTO对象
     * @return Enterprise
     */
    Enterprise convertEnterprise(EnterpriseDTO enterpriseDto);

    /**
     * enterpriseSaveDto转换为Enterprise
     *
     * @param enterpriseSaveDto 企业信息表保存对象
     * @return Enterprise
     */
    Enterprise convertEnterprise(EnterpriseSaveDTO enterpriseSaveDto);

    /**
     * enterpriseUpdateDto转换为Enterprise
     *
     * @param enterpriseUpdateDto 企业信息表更新对象
     * @return Enterprise
     */
    Enterprise convertEnterprise(EnterpriseUpdateDTO enterpriseUpdateDto);

    /**
     * 企业信息表保存对象转换为企业信息表
     *
     * @param enterpriseAndQualificationSaveDTO 企业And资质保存请求参数
     * @return Enterprise
     */
    Enterprise convertEnterpriseAndQualificationDTO(EnterpriseAndQualificationSaveDTO enterpriseAndQualificationSaveDTO);

    /**
     * Enterprise转换为EnterpriseVO
     *
     * @param enterprise 企业信息表DTO对象
     * @return EnterpriseVO
     */
    EnterpriseVO convertEnterpriseVo(Enterprise enterprise);

    /**
     * enterprise列表转换为EnterpriseVO列表
     *
     * @param enterpriseList 企业信息表列表
     * @return List<EnterpriseVO>
     */
    List<EnterpriseVO> convertEnterpriseVoList(List<Enterprise> enterpriseList);

    /**
     * 企业信息表分页对象转换为EnterpriseVO分页对象
     *
     * @param enterprisePage 企业信息表分页对象
     * @return Page<EnterpriseVO>
     */
    Page<EnterpriseVO> convertEnterpriseVoPage(Page<Enterprise> enterprisePage);

    /**
     * 转换企业信息。
     *
     * @param enterprise 企业参数
     * @return 处理结果
     */
    EnterpriseInfo convertEnterpriseInfo(Enterprise enterprise);
}
