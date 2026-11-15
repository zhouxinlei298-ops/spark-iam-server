package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 社交供应商密钥审计 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Mapper
public interface SocialProviderSecretAuditConvert {

    SocialProviderSecretAuditConvert INSTANCE = Mappers.getMapper(SocialProviderSecretAuditConvert.class);

    /**
     * socialProviderSecretAuditDto转换为SocialProviderSecretAudit
     *
     * @param socialProviderSecretAuditDto 社交供应商密钥审计DTO对象
     * @return SocialProviderSecretAudit
     */
    SocialProviderSecretAudit convertSocialProviderSecretAudit(SocialProviderSecretAuditDTO socialProviderSecretAuditDto);

    /**
     * socialProviderSecretAuditSaveDto转换为SocialProviderSecretAudit
     *
     * @param socialProviderSecretAuditSaveDto 社交供应商密钥审计保存对象
     * @return SocialProviderSecretAudit
     */
    SocialProviderSecretAudit convertSocialProviderSecretAudit(SocialProviderSecretAuditSaveDTO socialProviderSecretAuditSaveDto);

    /**
     * socialProviderSecretAuditUpdateDto转换为SocialProviderSecretAudit
     *
     * @param socialProviderSecretAuditUpdateDto 社交供应商密钥审计更新对象
     * @return SocialProviderSecretAudit
     */
    SocialProviderSecretAudit convertSocialProviderSecretAudit(SocialProviderSecretAuditUpdateDTO socialProviderSecretAuditUpdateDto);

    /**
     * SocialProviderSecretAudit转换为SocialProviderSecretAuditVO
     *
     * @param socialProviderSecretAudit 社交供应商密钥审计DTO对象
     * @return SocialProviderSecretAuditVO
     */
    SocialProviderSecretAuditVO convertSocialProviderSecretAuditVo(SocialProviderSecretAudit socialProviderSecretAudit);

    /**
     * socialProviderSecretAudit列表转换为SocialProviderSecretAuditVO列表
     *
     * @param socialProviderSecretAuditList 社交供应商密钥审计列表
     * @return List<SocialProviderSecretAuditVO>
     */
    List<SocialProviderSecretAuditVO> convertSocialProviderSecretAuditVoList(List<SocialProviderSecretAudit> socialProviderSecretAuditList);

    /**
     * 社交供应商密钥审计分页对象转换为SocialProviderSecretAuditVO分页对象
     *
     * @param socialProviderSecretAuditPage 社交供应商密钥审计分页对象
     * @return Page<SocialProviderSecretAuditVO>
     */
    Page<SocialProviderSecretAuditVO> convertSocialProviderSecretAuditVoPage(Page<SocialProviderSecretAudit> socialProviderSecretAuditPage);
}
