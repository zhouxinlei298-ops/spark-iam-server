package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.application.model.UserSummarySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.port.UserSummarySnapshotPort;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import org.springframework.stereotype.Component;

/**
 * 用户领域负责实体到最小授权摘要的映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class UserSummarySnapshotAdapter implements UserSummarySnapshotPort {
    private final UserRepository userRepository;

    @Override
    public List<UserSummarySnapshot> listByIds(Collection<Long> userIds) {
        return Collections.unmodifiableList(userRepository.listByIds(userIds).stream()
                .map(this::snapshot).collect(Collectors.toList()));
    }

    @Override
    public UserSummarySnapshot getByTenantIdAndUsername(String tenantId, String username) {
        User user = userRepository.getByTenantIdAndUsername(tenantId, username);
        return user == null ? null : snapshot(user);
    }

    private UserSummarySnapshot snapshot(User user) {
        return UserSummarySnapshot.builder().id(user.getId()).tenantId(user.getTenantId())
                .username(user.getUsername()).name(user.getName()).build();
    }
}
