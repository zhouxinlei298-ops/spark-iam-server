package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;

/**
 * <p>
 * 密码拦截 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
public interface PasswordBlockRepository extends IService<PasswordBlock> {

    /**
     * 判断候选密码是否命中当前租户启用中的泄露密码名单。
     *
     * <p>候选明文不得作为 SQL 参数（会随 DEBUG SQL 日志、数据库审计 / 慢日志落盘）：
     * 只取启用条目的名单值，在应用内等值比对。</p>
     *
     * @param password 候选明文密码
     * @return 命中时返回 {@code true}
     */
    boolean containsEnabled(String password);
}
