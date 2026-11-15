package com.github.sparkzxl.oauth.administration.shared.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationCacheVO;

/**
 * 应用缓存 服务类
 *
 * @author zhouxinlei
 * @since 2025-01-07 11:27:37
 */
public interface ApplicationCacheService {

    /**
     * 查询键分页。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param key     键参数
     * @param type    缓存类型（可为空）
     * @return 分页结果
     */
    Page<ApplicationCacheVO> findKeyPage(Integer current, Integer size, String key, String type);

    /**
     * del键。
     *
     * @param key 键参数
     * @return 是否成功
     */
    boolean delKey(String key);

    /**
     * 清理键。
     *
     * @param key 键参数
     * @return 受影响行数
     */
    long clearByKey(String key);

}
