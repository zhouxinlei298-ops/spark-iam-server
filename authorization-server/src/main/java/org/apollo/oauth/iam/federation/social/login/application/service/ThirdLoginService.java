package org.apollo.oauth.iam.federation.social.login.application.service;

import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;

/**
 * 非标准第三方登录注册快照的用户中心持久化服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface ThirdLoginService {

    /**
     * 在一个事务中保存调用方组装好的注册快照并签发 token。
     *
     * @param command 完整注册快照
     * @return 本地认证身份
     */
    ThirdLoginApplicationResult save(ThirdLoginApplicationCommand command);
}
