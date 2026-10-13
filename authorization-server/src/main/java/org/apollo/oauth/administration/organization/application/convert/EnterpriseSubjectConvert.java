package org.apollo.oauth.administration.organization.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 企业基本户信息 转换类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Mapper
public interface EnterpriseSubjectConvert {

    EnterpriseSubjectConvert INSTANCE = Mappers.getMapper(EnterpriseSubjectConvert.class);

    /**
     * enterpriseSubjectDto转换为EnterpriseSubject
     *
     * @param enterpriseSubjectDto 企业基本户信息DTO对象
     * @return EnterpriseSubject
     */
    EnterpriseSubject convertEnterpriseSubject(EnterpriseSubjectDTO enterpriseSubjectDto);

    /**
     * enterpriseSubjectSaveDto转换为EnterpriseSubject
     *
     * @param enterpriseSubjectSaveDto 企业基本户信息保存对象
     * @return EnterpriseSubject
     */
    EnterpriseSubject convertEnterpriseSubject(EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto);

    /**
     * enterpriseSubjectUpdateDto转换为EnterpriseSubject
     *
     * @param enterpriseSubjectUpdateDto 企业基本户信息更新对象
     * @return EnterpriseSubject
     */
    EnterpriseSubject convertEnterpriseSubject(EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto);

    /**
     * EnterpriseSubject转换为EnterpriseSubjectVO
     *
     * @param enterpriseSubject 企业基本户信息DTO对象
     * @return EnterpriseSubjectVO
     */
    EnterpriseSubjectVO convertEnterpriseSubjectVo(EnterpriseSubject enterpriseSubject);

    /**
     * enterpriseSubject列表转换为EnterpriseSubjectVO列表
     *
     * @param enterpriseSubjectList 企业基本户信息列表
     * @return List<EnterpriseSubjectVO>
     */
    List<EnterpriseSubjectVO> convertEnterpriseSubjectVoList(List<EnterpriseSubject> enterpriseSubjectList);

    /**
     * 企业基本户信息分页对象转换为EnterpriseSubjectVO分页对象
     *
     * @param enterpriseSubjectPage 企业基本户信息分页对象
     * @return Page<EnterpriseSubjectVO>
     */
    Page<EnterpriseSubjectVO> convertEnterpriseSubjectVoPage(Page<EnterpriseSubject> enterpriseSubjectPage);
}
