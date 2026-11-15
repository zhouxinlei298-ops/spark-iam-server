package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Registered客户端快照查询适配器。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RegisteredClientSnapshotQueryAdapter implements RegisteredClientSnapshotQueryPort {

    private final RegisteredClientSnapshotQuery delegate;

    /**
     * RegisteredClientSnapshotQueryAdapter构造器。
     *
     * @param delegate delegate参数
     */
    public RegisteredClientSnapshotQueryAdapter(RegisteredClientSnapshotQuery delegate) {
        this.delegate = delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<RegisteredClientSnapshot> findByApplicationId(ApplicationId applicationId) {
        return delegate.findByApplicationId(applicationId);
    }
}
