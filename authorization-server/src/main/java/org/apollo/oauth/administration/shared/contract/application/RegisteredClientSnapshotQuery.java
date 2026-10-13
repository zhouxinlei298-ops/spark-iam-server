package org.apollo.oauth.administration.shared.contract.application;

import java.util.Optional;
import org.apollo.oauth.sharedkernel.application.ApplicationId;

/**
 * Registered客户端快照查询对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface RegisteredClientSnapshotQuery {

    /**
     * 查询应用ID。
     *
     * @param applicationId 应用ID
     * @return 查询结果，可能为空
     */
    Optional<RegisteredClientSnapshot> findByApplicationId(ApplicationId applicationId);
}
