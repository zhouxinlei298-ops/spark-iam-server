package com.github.sparkzxl.oauth.administration.shared.application.port;

/**
 * <p>
 * 当前请求主体标识读取端口
 * </p>
 * <p>
 * 用于审计、事件等允许操作人缺省的场景：只读取原始主体标识，不做校验也不抛出。未登录时返回宿主上下文的
 * 默认值（当前实现为 {@code "0"}），因此需要"操作人必须存在且合法"的场景必须改用
 * {@link AuthenticatedUserContext#requiredSubject()}。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface CurrentSubjectProvider {

    /**
     * 读取当前请求主体标识的字符串形式。
     *
     * @return 当前主体标识；无主体上下文时返回宿主默认值
     */
    String currentSubjectId();
}
