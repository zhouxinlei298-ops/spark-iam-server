package org.apollo.oauth.administration.api.sociallogin;

/**
 * 第三方登录应用Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface ThirdLoginApplicationOperations {

    /**
     * 保存。
     *
     * @param command 命令参数
     * @return 处理结果
     */
    ThirdLoginApplicationResult save(ThirdLoginApplicationCommand command);
}
