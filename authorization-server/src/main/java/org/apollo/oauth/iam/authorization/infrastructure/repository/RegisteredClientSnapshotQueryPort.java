package org.apollo.oauth.iam.authorization.infrastructure.repository;

import java.util.Optional;
import org.apollo.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.apollo.oauth.sharedkernel.application.ApplicationId;

/**
 * Registered客户端快照查询Port。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public interface RegisteredClientSnapshotQueryPort {

    /**
     * 查询应用ID。
     *
     * @param applicationId 应用ID
     * @return 查询结果，可能为空
     */
    Optional<RegisteredClientSnapshot> findByApplicationId(ApplicationId applicationId);
}
