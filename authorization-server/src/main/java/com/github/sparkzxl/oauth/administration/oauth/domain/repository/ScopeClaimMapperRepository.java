package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ScopeClaimMapper;

/**
 * <p>
 * Scope扩展声明映射器 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface ScopeClaimMapperRepository extends IService<ScopeClaimMapper> {

    /**
     * 查询启用作用域编码列表。
     *
     * @param scopeCodes 作用域编码参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ScopeClaimMapper> listEnabledByScopeCodes(Collection<String> scopeCodes);

}
