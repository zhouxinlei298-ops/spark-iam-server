package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionDenyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationTotpEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;

/**
 * 授权交互应用服务。
 *
 * <p>负责协调 SparkIAM 服务端授权交互过程中的登录、授权确认、拒绝以及多因素认证操作。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface AuthorizationInteractionService {

    /**
     * 获取指定授权交互的展示模型。
     *
     * @param interactionId 授权交互标识
     * @return 授权交互展示模型
     */
    LoginInteractionVO getInteraction(String interactionId);

    /**
     * 使用入口层已解析的交互快照获取展示模型。
     *
     * <p>默认实现回退到按标识读取，保证既有调用方行为不变；实现类应覆盖为
     * "不重复读取交互存储"的路径。</p>
     *
     * @param context 入口层已解析的交互快照
     * @return 授权交互展示模型
     */
    default LoginInteractionVO getInteraction(AuthorizationInteractionContext context) {
        return getInteraction(context.interactionId());
    }

    /**
     * 读取本次交互内的一次性 TOTP 绑定材料（二维码）。
     *
     * <p>绑定材料含一次性 secret，因此不进入交互展示模型与挑战公开数据；只有同时持有
     * 交互标识与 CSRF 令牌、且主体/租户/客户端均匹配时才返回，且不消费材料（允许刷新页面重看）。</p>
     *
     * @param interactionId 授权交互标识
     * @param csrfToken     本次交互的 CSRF 令牌
     * @return 二维码材料视图
     */
    AuthorizationTotpEnrollmentVO totpEnrollment(String interactionId, String csrfToken);

    /**
     * 使用入口层已解析的交互快照读取一次性 TOTP 绑定材料。
     *
     * @param context   入口层已解析的交互快照
     * @param csrfToken 本次交互的 CSRF 令牌
     * @return 二维码材料视图
     */
    default AuthorizationTotpEnrollmentVO totpEnrollment(AuthorizationInteractionContext context, String csrfToken) {
        return totpEnrollment(context.interactionId(), csrfToken);
    }

    /**
     * 处理 typed command、已认证恢复或同意决策。
     *
     * @param request 恢复请求，包含交互标识、CSRF 令牌和同意结果
     * @return 授权交互恢复结果
     */
    AuthorizationInteractionResumeResult resume(AuthorizationInteractionResumeDTO request);

    /**
     * 使用入口层已解析的交互快照处理 typed command、已认证恢复或同意决策。
     *
     * @param context 入口层已解析的交互快照
     * @param request 恢复请求
     * @return 授权交互恢复结果
     */
    default AuthorizationInteractionResumeResult resume(AuthorizationInteractionContext context,
                                                        AuthorizationInteractionResumeDTO request) {
        return resume(request);
    }

    /**
     * 拒绝当前授权请求。
     *
     * @param request 拒绝请求，包含交互标识和 CSRF 令牌
     * @return 授权端点渲染结果
     */
    IamResponse deny(AuthorizationInteractionDenyDTO request);

    /**
     * 使用入口层已解析的交互快照拒绝当前授权请求。
     *
     * @param context 入口层已解析的交互快照
     * @param request 拒绝请求
     * @return 授权端点渲染结果
     */
    default IamResponse deny(AuthorizationInteractionContext context, AuthorizationInteractionDenyDTO request) {
        return deny(request);
    }

    /**
     * 重新发送。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    IamResponse resend(AuthorizationInteractionResumeDTO request);

    /**
     * 使用入口层已解析的交互快照重发附加验证挑战。
     *
     * @param context 入口层已解析的交互快照
     * @param request 统一恢复请求
     * @return 授权端点渲染结果
     */
    default IamResponse resend(AuthorizationInteractionContext context,
                               AuthorizationInteractionResumeDTO request) {
        return resend(request);
    }
}
