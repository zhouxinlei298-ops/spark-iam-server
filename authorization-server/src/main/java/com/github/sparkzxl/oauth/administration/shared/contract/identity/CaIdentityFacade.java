package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import java.time.LocalDateTime;

/**
 * CA身份Facade。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface CaIdentityFacade {

    /**
     * 解析。
     *
     * @param tenantId                租户ID
     * @param certificateSubject      certificate主体参数
     * @param certificateSerialNumber certificateSerial编号参数
     * @param effectiveTime           effectiveTime参数
     * @param expirationTime          expirationTime参数
     * @return 处理结果
     */
    AuthenticatedIdentitySnapshot resolve(String tenantId, String certificateSubject,
                                          String certificateSerialNumber, LocalDateTime effectiveTime,
                                          LocalDateTime expirationTime);
}
