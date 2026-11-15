package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 社交供应商 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Mapper
public interface SocialProviderConvert {

    SocialProviderConvert INSTANCE = Mappers.getMapper(SocialProviderConvert.class);

    /**
     * socialProviderDto转换为SocialProvider
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @return SocialProvider
     */
    SocialProvider convertSocialProvider(SocialProviderDTO socialProviderDto);

    /**
     * socialProviderSaveDto转换为SocialProvider
     *
     * @param socialProviderSaveDto 社交供应商保存对象
     * @return SocialProvider
     */
    SocialProvider convertSocialProvider(SocialProviderSaveDTO socialProviderSaveDto);

    /**
     * socialProviderUpdateDto转换为SocialProvider
     *
     * @param socialProviderUpdateDto 社交供应商更新对象
     * @return SocialProvider
     */
    SocialProvider convertSocialProvider(SocialProviderUpdateDTO socialProviderUpdateDto);

    /**
     * SocialProvider转换为SocialProviderVO
     *
     * @param socialProvider 社交供应商DTO对象
     * @return SocialProviderVO
     */
    SocialProviderVO convertSocialProviderVo(SocialProvider socialProvider);

    /**
     * socialProvider列表转换为SocialProviderVO列表
     *
     * @param socialProviderList 社交供应商列表
     * @return List<SocialProviderVO>
     */
    List<SocialProviderVO> convertSocialProviderVoList(List<SocialProvider> socialProviderList);

    /**
     * 社交供应商分页对象转换为SocialProviderVO分页对象
     *
     * @param socialProviderPage 社交供应商分页对象
     * @return Page<SocialProviderVO>
     */
    Page<SocialProviderVO> convertSocialProviderVoPage(Page<SocialProvider> socialProviderPage);
}
