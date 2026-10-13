package org.apollo.oauth.administration.sociallogin.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;

/**
 * <p>
 * 三方登录用户 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
public interface ThirdLoginUserRepository extends IService<ThirdLoginUser> {

    /**
     * 查询平台And手机号列表。
     *
     * @param platform 平台参数
     * @param mobile   手机号参数
     * @return 处理结果
     */
    ThirdLoginUser listByPlatformAndMobile(String platform, String mobile);

    /**
     * 获取平台AndUuid。
     *
     * @param platform 平台参数
     * @param uuid     uuid参数
     * @return 处理结果
     */
    ThirdLoginUser getByPlatformAndUuid(String platform, String uuid);

    /**
     * 根据第三方平台用户uid列表查询第三方平台用户列表
     *
     * @param uuidList 第三方平台用户uid列表
     * @return List<ThirdLoginUser>
     */
    List<ThirdLoginUser> listByUuidList(List<String> uuidList);

    /**
     * 根据手机号查询三方用户数量
     *
     * @param mobile   手机号
     * @param platform 平台参数
     * @return Long
     */
    Long countByMobile(String platform, String mobile);

    /**
     * 根据手机号查询三方用户信息
     *
     * @param mobile   手机号
     * @param platform 平台参数
     * @return User
     */
    ThirdLoginUser getByMobile(String platform, String mobile);

}
