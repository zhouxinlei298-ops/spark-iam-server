package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用客户端密钥轮换配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientSecretConvert {

    ApplicationClientSecretConvert INSTANCE = Mappers.getMapper(ApplicationClientSecretConvert.class);

    /**
     * applicationClientSecretDto转换为ApplicationClientSecret
     *
     * @param applicationClientSecretDto 应用客户端密钥轮换配置DTO对象
     * @return ApplicationClientSecret
     */
    ApplicationClientSecret convertApplicationClientSecret(ApplicationClientSecretDTO applicationClientSecretDto);

    /**
     * applicationClientSecretSaveDto转换为ApplicationClientSecret
     *
     * @param applicationClientSecretSaveDto 应用客户端密钥轮换配置保存对象
     * @return ApplicationClientSecret
     */
    ApplicationClientSecret convertApplicationClientSecret(ApplicationClientSecretSaveDTO applicationClientSecretSaveDto);

    /**
     * applicationClientSecretUpdateDto转换为ApplicationClientSecret
     *
     * @param applicationClientSecretUpdateDto 应用客户端密钥轮换配置更新对象
     * @return ApplicationClientSecret
     */
    ApplicationClientSecret convertApplicationClientSecret(ApplicationClientSecretUpdateDTO applicationClientSecretUpdateDto);

    /**
     * ApplicationClientSecret转换为ApplicationClientSecretVO
     *
     * @param applicationClientSecret 应用客户端密钥轮换配置DTO对象
     * @return ApplicationClientSecretVO
     */
    ApplicationClientSecretVO convertApplicationClientSecretVo(ApplicationClientSecret applicationClientSecret);

    /**
     * applicationClientSecret列表转换为ApplicationClientSecretVO列表
     *
     * @param applicationClientSecretList 应用客户端密钥轮换配置列表
     * @return List<ApplicationClientSecretVO>
     */
    List<ApplicationClientSecretVO> convertApplicationClientSecretVoList(List<ApplicationClientSecret> applicationClientSecretList);

    /**
     * 应用客户端密钥轮换配置分页对象转换为ApplicationClientSecretVO分页对象
     *
     * @param applicationClientSecretPage 应用客户端密钥轮换配置分页对象
     * @return Page<ApplicationClientSecretVO>
     */
    Page<ApplicationClientSecretVO> convertApplicationClientSecretVoPage(Page<ApplicationClientSecret> applicationClientSecretPage);
}
