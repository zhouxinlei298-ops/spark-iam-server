package org.apollo.oauth.iam.authorization.infrastructure.repository;

import java.util.Optional;
import org.apollo.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.apollo.oauth.sharedkernel.application.ApplicationId;

/**
 * <p>
 * 注册客户端快照查询端口。
 * </p>
 *
 * <p>IAM authorization runtime 只读取跨域注册客户端快照，不依赖 Administration 持久化实体。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-05
 * @see org.apollo.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotQueryAdapter
 */
public interface RegisteredClientSnapshotQueryPort {

    /**
     * 按应用 ID 查询注册客户端快照。
     *
     * @param applicationId 应用 ID
     * @return 注册客户端快照；应用或客户端不存在时为空
     */
    Optional<RegisteredClientSnapshot> findByApplicationId(ApplicationId applicationId);
}
