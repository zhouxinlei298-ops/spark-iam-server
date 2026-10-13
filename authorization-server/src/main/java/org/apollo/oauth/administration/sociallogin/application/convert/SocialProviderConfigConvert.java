package org.apollo.oauth.administration.sociallogin.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderConfigDTO;
import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderConfigSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderConfigUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderConfigVO;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProviderConfig;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 社交供应商配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Mapper
public interface SocialProviderConfigConvert {

    SocialProviderConfigConvert INSTANCE = Mappers.getMapper(SocialProviderConfigConvert.class);

    /**
     * socialProviderConfigDto转换为SocialProviderConfig
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @return SocialProviderConfig
     */
    SocialProviderConfig convertSocialProviderConfig(SocialProviderConfigDTO socialProviderConfigDto);

    /**
     * socialProviderConfigSaveDto转换为SocialProviderConfig
     *
     * @param socialProviderConfigSaveDto 社交供应商配置保存对象
     * @return SocialProviderConfig
     */
    SocialProviderConfig convertSocialProviderConfig(SocialProviderConfigSaveDTO socialProviderConfigSaveDto);

    /**
     * socialProviderConfigUpdateDto转换为SocialProviderConfig
     *
     * @param socialProviderConfigUpdateDto 社交供应商配置更新对象
     * @return SocialProviderConfig
     */
    SocialProviderConfig convertSocialProviderConfig(SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto);

    /**
     * SocialProviderConfig转换为SocialProviderConfigVO
     *
     * @param socialProviderConfig 社交供应商配置DTO对象
     * @return SocialProviderConfigVO
     */
    SocialProviderConfigVO convertSocialProviderConfigVo(SocialProviderConfig socialProviderConfig);

    /**
     * socialProviderConfig列表转换为SocialProviderConfigVO列表
     *
     * @param socialProviderConfigList 社交供应商配置列表
     * @return List<SocialProviderConfigVO>
     */
    List<SocialProviderConfigVO> convertSocialProviderConfigVoList(List<SocialProviderConfig> socialProviderConfigList);

    /**
     * 社交供应商配置分页对象转换为SocialProviderConfigVO分页对象
     *
     * @param socialProviderConfigPage 社交供应商配置分页对象
     * @return Page<SocialProviderConfigVO>
     */
    Page<SocialProviderConfigVO> convertSocialProviderConfigVoPage(Page<SocialProviderConfig> socialProviderConfigPage);
}
