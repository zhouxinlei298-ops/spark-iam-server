package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecuritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 密码安全配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface PasswordSecurityConvert {

    PasswordSecurityConvert INSTANCE = Mappers.getMapper(PasswordSecurityConvert.class);

    /**
     * passwordSecurityDto转换为PasswordSecurity
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @return PasswordSecurity
     */
    PasswordSecurity convertPasswordSecurity(PasswordSecurityDTO passwordSecurityDto);

    /**
     * passwordSecuritySaveDto转换为PasswordSecurity
     *
     * @param passwordSecuritySaveDto 密码安全配置保存对象
     * @return PasswordSecurity
     */
    PasswordSecurity convertPasswordSecurity(PasswordSecuritySaveDTO passwordSecuritySaveDto);

    /**
     * passwordSecurityUpdateDto转换为PasswordSecurity
     *
     * @param passwordSecurityUpdateDto 密码安全配置更新对象
     * @return PasswordSecurity
     */
    PasswordSecurity convertPasswordSecurity(PasswordSecurityUpdateDTO passwordSecurityUpdateDto);

    /**
     * PasswordSecurity转换为PasswordSecurityVO
     *
     * @param passwordSecurity 密码安全配置DTO对象
     * @return PasswordSecurityVO
     */
    PasswordSecurityVO convertPasswordSecurityVo(PasswordSecurity passwordSecurity);

    /**
     * passwordSecurity列表转换为PasswordSecurityVO列表
     *
     * @param passwordSecurityList 密码安全配置列表
     * @return List<PasswordSecurityVO>
     */
    List<PasswordSecurityVO> convertPasswordSecurityVoList(List<PasswordSecurity> passwordSecurityList);

    /**
     * 密码安全配置分页对象转换为PasswordSecurityVO分页对象
     *
     * @param passwordSecurityPage 密码安全配置分页对象
     * @return Page<PasswordSecurityVO>
     */
    Page<PasswordSecurityVO> convertPasswordSecurityVoPage(Page<PasswordSecurity> passwordSecurityPage);
}
