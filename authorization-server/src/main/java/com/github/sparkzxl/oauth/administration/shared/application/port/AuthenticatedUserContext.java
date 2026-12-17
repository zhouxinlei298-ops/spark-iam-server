package com.github.sparkzxl.oauth.administration.shared.application.port;

import com.github.sparkzxl.core.support.LoginExpireException;

/**
 * <p>
 * Administration 当前认证用户读取端口
 * </p>
 * <p>
 * 所有自服务与管理操作都必须通过本端口读取当前用户标识、账号和租户；请求上下文（线程上下文、
 * Servlet 绑定、框架身份类型）属于宿主 infrastructure 细节，应用层不得直接读取。
 * </p>
 * <p>
 * 登录态缺失、用户标识非法或租户缺失统一按登录过期处理，避免散落的参数校验异常把认证问题伪装成
 * 4xx 业务错误；缺失上下文时必须 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface AuthenticatedUserContext {

    /**
     * 读取当前登录主体标识。
     *
     * @return 非空且可转换为正数的主体标识
     * @throws LoginExpireException 登录态缺失或主体标识非法时抛出
     */
    String requiredSubject();

    /**
     * 读取当前登录用户 ID。
     *
     * @return 当前登录用户 ID
     * @throws LoginExpireException 登录态缺失、主体标识非法或不是正数时抛出
     */
    Long requiredUserId();

    /**
     * 读取当前登录账号；账号为空时回退为主体标识。
     *
     * @return 当前登录账号或主体标识
     * @throws LoginExpireException 登录态缺失或主体标识非法时抛出
     */
    String requiredPrincipalName();

    /**
     * 读取当前登录租户 ID。
     *
     * @return 当前登录租户 ID
     * @throws LoginExpireException 租户上下文缺失时抛出
     */
    String requiredTenantId();

    /**
     * 读取当前登录用户类型。
     *
     * <p>来自受信管理面上下文（{@code userType} 声明）；缺失时返回 {@code null}，
     * 需要判定平台管理员的调用方须按 fail-closed 处理。</p>
     *
     * @return 当前登录用户类型；上下文未提供时为 {@code null}
     */
    String currentUserType();

    /**
     * 读取审计展示用的操作人名称；缺失时返回空串，由审计字段自身决定是否可空。
     *
     * @return 当前登录名称，未设置时为空串
     */
    String operatorName();
}
