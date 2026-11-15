package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationMfaUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationMfaVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用多因素认证配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface ApplicationMfaConvert {

    ApplicationMfaConvert INSTANCE = Mappers.getMapper(ApplicationMfaConvert.class);

    /**
     * applicationMfaUpdateDto转换为ApplicationMfa
     *
     * @param applicationMfaUpdateDto 应用多因素认证配置更新对象
     * @return ApplicationMfa
     */
    ApplicationMfa convertApplicationMfa(ApplicationMfaUpdateDTO applicationMfaUpdateDto);

    /**
     * ApplicationMfa转换为ApplicationMfaVO
     *
     * @param applicationMfa 应用多因素认证配置DTO对象
     * @return ApplicationMfaVO
     */
    ApplicationMfaVO convertApplicationMfaVo(ApplicationMfa applicationMfa);

    /**
     * applicationMfa列表转换为ApplicationMfaVO列表
     *
     * @param applicationMfaList 应用多因素认证配置列表
     * @return List<ApplicationMfaVO>
     */
    List<ApplicationMfaVO> convertApplicationMfaVoList(List<ApplicationMfa> applicationMfaList);
}
