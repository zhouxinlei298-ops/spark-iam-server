package org.apollo.oauth.administration.sociallogin.domain.repository;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserBindingDTO;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUserBinding;

/**
 * 第三方登录用户绑定仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public interface ThirdLoginUserBindingRepository extends IService<ThirdLoginUserBinding> {

    /**
     * 替换绑定。
     *
     * @param thirdLoginUserId 第三方登录用户ID
     * @param bindings         绑定参数
     */
    void replaceBindings(Long thirdLoginUserId, List<ThirdLoginUserBindingDTO> bindings);

    /**
     * 查询第三方登录用户ID列表。
     *
     * @param thirdLoginUserId 第三方登录用户ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ThirdLoginUserBinding> listByThirdLoginUserId(Long thirdLoginUserId);

    /**
     * 分页账号。
     *
     * @param page  分页参数
     * @param query 查询参数
     * @return 分页结果
     */
    Page<ThirdLoginUserAccountVO> pageAccounts(Page<ThirdLoginUserAccountVO> page,
                                               ThirdLoginUserAccountDTO query);

    /**
     * 移除第三方登录用户ID。
     *
     * @param thirdLoginUserId 第三方登录用户ID
     */
    void removeByThirdLoginUserId(Long thirdLoginUserId);

    /**
     * 转换为绑定模型。
     *
     * @param bindings 绑定参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ThirdLoginUserBindingDTO> toBindingModels(List<ThirdLoginUserBinding> bindings);

    /**
     * 查询第三方登录用户ID用户ID列表。
     *
     * @param userIds 用户ID集合
     * @return 结果列表，无匹配记录时为空
     */
    List<Long> listThirdLoginUserIdsByUserIds(List<Long> userIds);
}
