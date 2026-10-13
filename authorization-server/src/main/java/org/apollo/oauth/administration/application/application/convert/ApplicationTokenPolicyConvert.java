package org.apollo.oauth.administration.application.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicySaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyUpdateDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationTokenPolicyVO;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用令牌TTL覆盖策略 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationTokenPolicyConvert {

    ApplicationTokenPolicyConvert INSTANCE = Mappers.getMapper(ApplicationTokenPolicyConvert.class);

    /**
     * applicationTokenPolicyDto转换为ApplicationTokenPolicy
     *
     * @param applicationTokenPolicyDto 应用令牌TTL覆盖策略DTO对象
     * @return ApplicationTokenPolicy
     */
    ApplicationTokenPolicy convertApplicationTokenPolicy(ApplicationTokenPolicyDTO applicationTokenPolicyDto);

    /**
     * applicationTokenPolicySaveDto转换为ApplicationTokenPolicy
     *
     * @param applicationTokenPolicySaveDto 应用令牌TTL覆盖策略保存对象
     * @return ApplicationTokenPolicy
     */
    ApplicationTokenPolicy convertApplicationTokenPolicy(ApplicationTokenPolicySaveDTO applicationTokenPolicySaveDto);

    /**
     * applicationTokenPolicyUpdateDto转换为ApplicationTokenPolicy
     *
     * @param applicationTokenPolicyUpdateDto 应用令牌TTL覆盖策略更新对象
     * @return ApplicationTokenPolicy
     */
    ApplicationTokenPolicy convertApplicationTokenPolicy(ApplicationTokenPolicyUpdateDTO applicationTokenPolicyUpdateDto);

    /**
     * ApplicationTokenPolicy转换为ApplicationTokenPolicyVO
     *
     * @param applicationTokenPolicy 应用令牌TTL覆盖策略DTO对象
     * @return ApplicationTokenPolicyVO
     */
    ApplicationTokenPolicyVO convertApplicationTokenPolicyVo(ApplicationTokenPolicy applicationTokenPolicy);

    /**
     * applicationTokenPolicy列表转换为ApplicationTokenPolicyVO列表
     *
     * @param applicationTokenPolicyList 应用令牌TTL覆盖策略列表
     * @return List<ApplicationTokenPolicyVO>
     */
    List<ApplicationTokenPolicyVO> convertApplicationTokenPolicyVoList(List<ApplicationTokenPolicy> applicationTokenPolicyList);

    /**
     * 应用令牌TTL覆盖策略分页对象转换为ApplicationTokenPolicyVO分页对象
     *
     * @param applicationTokenPolicyPage 应用令牌TTL覆盖策略分页对象
     * @return Page<ApplicationTokenPolicyVO>
     */
    Page<ApplicationTokenPolicyVO> convertApplicationTokenPolicyVoPage(Page<ApplicationTokenPolicy> applicationTokenPolicyPage);
}
