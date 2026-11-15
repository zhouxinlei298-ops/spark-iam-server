package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;

/**
 * <p>
 * 当前登录主体"身份级别"自服务查询。
 * </p>
 *
 * <p>个人自服务只以登录态解析的主体为输入，不受工作租户切换影响；
 * BFF 会话初始化阶段没有租户选择，同样依赖这一语义。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
public interface PersonalIdentityService {

    /**
     * 查询当前登录主体的个人资料。
     *
     * @return 当前登录主体的个人资料视图，只含身份自服务与 BFF 会话装配需要的字段
     * @throws com.github.sparkzxl.core.support.LoginExpireException 登录态缺失、主体标识非法或主体已失效时抛出
     */
    PersonalInfo currentIdentity();
}
