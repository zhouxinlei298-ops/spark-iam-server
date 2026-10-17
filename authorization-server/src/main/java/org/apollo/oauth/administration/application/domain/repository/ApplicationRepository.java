package org.apollo.oauth.administration.application.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;

/**
 * <p>
 * 应用信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
public interface ApplicationRepository extends IService<Application> {

    /**
     * 根据应用ID查询应用
     *
     * @param appId 应用ID
     * @return Application
     */
    Application getByAppId(String appId);

    /** 全局命名空间检查，不走缓存，包含逻辑删除记录。 */
    boolean existsByAppIdGlobally(String appId);

    /**
     * 根据应用ID列表查询应用列表
     *
     * @param appIdList 应用ID列表
     * @return List<Application>
     */
    List<Application> listByAppIdList(List<String> appIdList);

}
