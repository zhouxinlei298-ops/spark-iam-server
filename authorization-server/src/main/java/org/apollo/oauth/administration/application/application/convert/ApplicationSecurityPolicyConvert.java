package org.apollo.oauth.administration.application.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicySaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationSecurityPolicyVO;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationSecurityPolicy;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用安全策略 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationSecurityPolicyConvert {

    ApplicationSecurityPolicyConvert INSTANCE = Mappers.getMapper(ApplicationSecurityPolicyConvert.class);

    /**
     * applicationSecurityPolicyDto转换为ApplicationSecurityPolicy
     *
     * @param applicationSecurityPolicyDto 应用安全策略DTO对象
     * @return ApplicationSecurityPolicy
     */
    ApplicationSecurityPolicy convertApplicationSecurityPolicy(ApplicationSecurityPolicyDTO applicationSecurityPolicyDto);

    /**
     * applicationSecurityPolicySaveDto转换为ApplicationSecurityPolicy
     *
     * @param applicationSecurityPolicySaveDto 应用安全策略保存对象
     * @return ApplicationSecurityPolicy
     */
    ApplicationSecurityPolicy convertApplicationSecurityPolicy(ApplicationSecurityPolicySaveDTO applicationSecurityPolicySaveDto);

    /**
     * applicationSecurityPolicyUpdateDto转换为ApplicationSecurityPolicy
     *
     * @param applicationSecurityPolicyUpdateDto 应用安全策略更新对象
     * @return ApplicationSecurityPolicy
     */
    ApplicationSecurityPolicy convertApplicationSecurityPolicy(ApplicationSecurityPolicyUpdateDTO applicationSecurityPolicyUpdateDto);

    /**
     * ApplicationSecurityPolicy转换为ApplicationSecurityPolicyVO
     *
     * @param applicationSecurityPolicy 应用安全策略DTO对象
     * @return ApplicationSecurityPolicyVO
     */
    ApplicationSecurityPolicyVO convertApplicationSecurityPolicyVo(ApplicationSecurityPolicy applicationSecurityPolicy);

    /**
     * applicationSecurityPolicy列表转换为ApplicationSecurityPolicyVO列表
     *
     * @param applicationSecurityPolicyList 应用安全策略列表
     * @return List<ApplicationSecurityPolicyVO>
     */
    List<ApplicationSecurityPolicyVO> convertApplicationSecurityPolicyVoList(List<ApplicationSecurityPolicy> applicationSecurityPolicyList);

    /**
     * 应用安全策略分页对象转换为ApplicationSecurityPolicyVO分页对象
     *
     * @param applicationSecurityPolicyPage 应用安全策略分页对象
     * @return Page<ApplicationSecurityPolicyVO>
     */
    Page<ApplicationSecurityPolicyVO> convertApplicationSecurityPolicyVoPage(Page<ApplicationSecurityPolicy> applicationSecurityPolicyPage);
}
