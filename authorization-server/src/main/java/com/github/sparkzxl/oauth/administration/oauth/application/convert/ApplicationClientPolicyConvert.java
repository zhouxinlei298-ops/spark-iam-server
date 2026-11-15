package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicyVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用客户端策略配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientPolicyConvert {

    ApplicationClientPolicyConvert INSTANCE = Mappers.getMapper(ApplicationClientPolicyConvert.class);

    /**
     * applicationClientPolicyDto转换为ApplicationClientPolicy
     *
     * @param applicationClientPolicyDto 应用客户端策略配置DTO对象
     * @return ApplicationClientPolicy
     */
    ApplicationClientPolicy convertApplicationClientPolicy(ApplicationClientPolicyDTO applicationClientPolicyDto);

    /**
     * applicationClientPolicySaveDto转换为ApplicationClientPolicy
     *
     * @param applicationClientPolicySaveDto 应用客户端策略配置保存对象
     * @return ApplicationClientPolicy
     */
    ApplicationClientPolicy convertApplicationClientPolicy(ApplicationClientPolicySaveDTO applicationClientPolicySaveDto);

    /**
     * applicationClientPolicyUpdateDto转换为ApplicationClientPolicy
     *
     * @param applicationClientPolicyUpdateDto 应用客户端策略配置更新对象
     * @return ApplicationClientPolicy
     */
    ApplicationClientPolicy convertApplicationClientPolicy(ApplicationClientPolicyUpdateDTO applicationClientPolicyUpdateDto);

    /**
     * ApplicationClientPolicy转换为ApplicationClientPolicyVO
     *
     * @param applicationClientPolicy 应用客户端策略配置DTO对象
     * @return ApplicationClientPolicyVO
     */
    ApplicationClientPolicyVO convertApplicationClientPolicyVo(ApplicationClientPolicy applicationClientPolicy);

    /**
     * applicationClientPolicy列表转换为ApplicationClientPolicyVO列表
     *
     * @param applicationClientPolicyList 应用客户端策略配置列表
     * @return List<ApplicationClientPolicyVO>
     */
    List<ApplicationClientPolicyVO> convertApplicationClientPolicyVoList(List<ApplicationClientPolicy> applicationClientPolicyList);

    /**
     * 应用客户端策略配置分页对象转换为ApplicationClientPolicyVO分页对象
     *
     * @param applicationClientPolicyPage 应用客户端策略配置分页对象
     * @return Page<ApplicationClientPolicyVO>
     */
    Page<ApplicationClientPolicyVO> convertApplicationClientPolicyVoPage(Page<ApplicationClientPolicy> applicationClientPolicyPage);
}
