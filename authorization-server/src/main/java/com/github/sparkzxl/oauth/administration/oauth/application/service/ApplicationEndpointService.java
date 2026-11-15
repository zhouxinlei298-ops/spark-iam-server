package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationEndpointVO;

/**
 * <p>
 * 应用端点信息 服务类（只读展示契约）
 * </p>
 * <p>
 * 端点信息不再持久化：每次按应用从部署可信域与 SparkIAM web settings 派生，管理端只读展示，
 * 因此不存在分页、新增、修改与删除语义。
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
public interface ApplicationEndpointService {

    /**
     * 按应用ID派生应用端点信息
     *
     * @param appId 应用ID
     * @return 端点展示对象；应用不存在时返回 {@code null}
     */
    ApplicationEndpointVO getByAppId(String appId);
}
