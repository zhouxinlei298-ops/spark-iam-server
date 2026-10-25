package org.apollo.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAndQualificationSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.infrastructure.entity.Enterprise;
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
     * 附件模型集合转持久化 JSON 字符串；写入时剥离短期地址与到期时间。
     *
     * @param models 附件模型集合
     * @return 仅含稳定字段的 JSON 字符串
     */
    default String map(java.util.List<com.github.sparkzxl.oss.attachment.UploadFileModel> models) {
        return com.github.sparkzxl.oss.attachment.AttachmentModelJson.write(models);
    }

    /**
     * 持久化 JSON 字符串还原为附件模型集合；读取后由响应增强统一刷新短期地址。
     *
     * @param json 持久化 JSON 字符串
     * @return 附件模型集合
     */
    default java.util.List<com.github.sparkzxl.oss.attachment.UploadFileModel> map(String json) {
        return com.github.sparkzxl.oss.attachment.AttachmentModelJson.read(json);
    }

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
