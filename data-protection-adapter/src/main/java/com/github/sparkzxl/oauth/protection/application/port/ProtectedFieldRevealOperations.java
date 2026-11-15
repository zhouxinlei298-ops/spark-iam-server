package com.github.sparkzxl.oauth.protection.application.port;

import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedProjectionView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealRequest;

/**
 * 受控明文揭示端口；调用方必须先完成授权、用途和租户校验。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectedFieldRevealOperations {

    /**
     * 查询揭示前置校验所需的投影快照。
     *
     * @param tenantId  租户 ID
     * @param ownerType 主体类型
     * @param ownerIds  主体 ID
     * @return 投影快照
     */
    List<ProtectedProjectionView> listProjections(String tenantId, String ownerType, Collection<Long> ownerIds);

    /**
     * 委托数据保护服务批量解密。
     *
     * @param request 已构造的揭示请求
     * @return 单条结果
     */
    List<ProtectedRevealItemOutcome> decrypt(ProtectedRevealRequest request);
}
