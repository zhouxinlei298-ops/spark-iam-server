package org.apollo.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseAuth;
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
