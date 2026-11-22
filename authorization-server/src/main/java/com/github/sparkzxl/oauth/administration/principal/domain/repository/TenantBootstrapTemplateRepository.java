package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 租户初始化模板：新租户聚合初始化契约的平台级数据化存储 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-11-22 13:29:14
 */
public interface TenantBootstrapTemplateRepository extends IService<TenantBootstrapTemplate> {

    /**
     * 查询当前启用的初始化模板（按编码；租户范围由租户拦截条件保证）。
     *
     * @param templateCode 模板编码参数
     * @return 激活模板；未配置时为 null
     */
    TenantBootstrapTemplate findActiveByCode(String templateCode);

    /**
     * 按编码查询模板行（不限启用状态）。
     *
     * <p>保存链路必须用它定位既有行：停用行若走「未配置→新建」分支会插出重复编码行，
     * 且缺 template_name 直接违反列约束（002 演练 F-6）。</p>
     *
     * @param templateCode 模板编码参数
     * @return 模板行（含停用）；不存在时为 null
     */
    TenantBootstrapTemplate findByCode(String templateCode);
}
