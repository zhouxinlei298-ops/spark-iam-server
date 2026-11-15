package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;

/**
 * <p>
 * 数据源配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
public interface DatasourceConfigRepository extends IService<DatasourceConfig> {

    /**
     * 根据编码查询数据源配置
     *
     * @param code 编码
     * @return DatasourceConfig
     */
    DatasourceConfig getByCode(String code);

}
