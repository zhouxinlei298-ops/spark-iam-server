package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;

/**
 * 分页 RBAC 数据装配器。
 *
 * <p>每种权限模型只装配自身对应的 {@code RBACData} 分支，避免不同模型的数据混装。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssemblerFactory
 */
public interface RBACDataPageAssembler {

    /**
     * 返回装配器支持的权限模型。
     *
     * @return 支持的权限模型
     */
    RBACModelEnum type();

    /**
     * 为当前页用户填充权限快照。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    void assemble(List<UserPageVO> records, UserPageEnhanceContext context);
}
