package org.apollo.oauth.administration.organization.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseQualification;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 企业资质 转换类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Mapper
public interface EnterpriseQualificationConvert {

    EnterpriseQualificationConvert INSTANCE = Mappers.getMapper(EnterpriseQualificationConvert.class);

    /**
     * enterpriseQualificationDto转换为EnterpriseQualification
     *
     * @param enterpriseQualificationDto 企业资质DTO对象
     * @return EnterpriseQualification
     */
    EnterpriseQualification convertEnterpriseQualification(EnterpriseQualificationDTO enterpriseQualificationDto);

    /**
     * enterpriseQualificationSaveDto转换为EnterpriseQualification
     *
     * @param enterpriseQualificationSaveDto 企业资质保存对象
     * @return EnterpriseQualification
     */
    EnterpriseQualification convertEnterpriseQualification(EnterpriseQualificationSaveDTO enterpriseQualificationSaveDto);

    /**
     * enterpriseQualificationUpdateDto转换为EnterpriseQualification
     *
     * @param enterpriseQualificationUpdateDto 企业资质更新对象
     * @return EnterpriseQualification
     */
    EnterpriseQualification convertEnterpriseQualification(EnterpriseQualificationUpdateDTO enterpriseQualificationUpdateDto);

    /**
     * EnterpriseQualification转换为EnterpriseQualificationVO
     *
     * @param enterpriseQualification 企业资质DTO对象
     * @return EnterpriseQualificationVO
     */
    EnterpriseQualificationVO convertEnterpriseQualificationVo(EnterpriseQualification enterpriseQualification);

    /**
     * enterpriseQualification列表转换为EnterpriseQualificationVO列表
     *
     * @param enterpriseQualificationList 企业资质列表
     * @return List<EnterpriseQualificationVO>
     */
    List<EnterpriseQualificationVO> convertEnterpriseQualificationVoList(List<EnterpriseQualification> enterpriseQualificationList);

    /**
     * 企业资质分页对象转换为EnterpriseQualificationVO分页对象
     *
     * @param enterpriseQualificationPage 企业资质分页对象
     * @return Page<EnterpriseQualificationVO>
     */
    Page<EnterpriseQualificationVO> convertEnterpriseQualificationVoPage(Page<EnterpriseQualification> enterpriseQualificationPage);
}
