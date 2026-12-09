package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;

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

    /**
     * 全局命名空间检查应用 ID 是否已存在。
     *
     * @param appId 应用 ID
     * @return 已存在时返回 {@code true}；查询包含逻辑删除记录且不走缓存
     */
    boolean existsByAppIdGlobally(String appId);

    /**
     * 根据应用ID列表查询应用列表
     *
     * @param appIdList 应用ID列表
     * @return List<Application>
     */
    List<Application> listByAppIdList(List<String> appIdList);

    /**
     * 同步客户端密钥明文镜像（ADR-0018）：镜像是「当前 ACTIVE 客户端密钥的明文」，只服务展示与下载。
     *
     * <p>传空即清空镜像（应用已无当前有效密钥，或镜像与哈希行对不上）；租户归属由应用层校验，
     * 本方法以主键与全局唯一应用标识为可信键。</p>
     *
     * @param id        应用主键
     * @param appId     应用ID
     * @param appSecret 当前有效客户端密钥明文；为空表示清空
     * @return 是否有行被更新
     */
    boolean updateSecretMirror(Long id, String appId, String appSecret);

}
