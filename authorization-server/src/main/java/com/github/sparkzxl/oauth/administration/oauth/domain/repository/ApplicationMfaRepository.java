package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;

/**
 * <p>
 * 应用多因素认证配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
public interface ApplicationMfaRepository extends IService<ApplicationMfa> {

    /**
     * 根据应用ID和场景查询应用多因素认证配置
     *
     * @param appId 应用ID
     * @param scene MFA场景
     * @return ApplicationMfa
     */
    ApplicationMfa getMfaByAppIdAndScene(String appId, String scene);

    /**
     * 根据应用ID查询全部场景多因素认证配置
     *
     * @param appId 应用ID
     * @return 配置列表
     */
    List<ApplicationMfa> listMfaByAppId(String appId);

    /**
     * 根据应用ID删除应用多因素认证配置
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

}
