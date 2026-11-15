package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientSnapshot;
import org.springframework.stereotype.Component;

/**
 * 从应用与客户端配置读取用户授权目标的适配器。
 *
 * <p>适配器把可用状态、逻辑删除和租户归属过滤收敛在 Administration 边界内，
 * IAM 运行时只消费不可变展示快照。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@Component
public class AdministrationUserAuthorizationClientQuery implements UserAuthorizationClientQuery {

    private final ApplicationRepository applicationRepository;
    private final ApplicationClientRepository applicationClientRepository;

    /**
     * 创建用户授权目标查询适配器
     *
     * @param applicationRepository       应用仓储
     * @param applicationClientRepository 应用客户端仓储
     */
    public AdministrationUserAuthorizationClientQuery(ApplicationRepository applicationRepository,
                                                      ApplicationClientRepository applicationClientRepository) {
        this.applicationRepository = applicationRepository;
        this.applicationClientRepository = applicationClientRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserAuthorizationClientSnapshot> listActiveByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        List<ApplicationClient> clients = applicationClientRepository.listAvailableByTenantId(tenantId);
        if (clients.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> appIds = new HashSet<>();
        for (ApplicationClient client : clients) {
            if (client != null && StringUtils.isNotBlank(client.getAppId())) {
                appIds.add(client.getAppId());
            }
        }
        Map<String, Application> applications = applications(appIds);
        List<UserAuthorizationClientSnapshot> result = new ArrayList<>(clients.size());
        for (ApplicationClient client : clients) {
            Application application = client == null ? null : applications.get(client.getAppId());
            UserAuthorizationClientSnapshot snapshot = snapshot(application, client, tenantId);
            if (snapshot != null) {
                result.add(snapshot);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserAuthorizationClientSnapshot> listCredentialRevocationTargetsByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        List<ApplicationClient> clients = applicationClientRepository.listNotDeletedByTenantId(tenantId);
        if (clients.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> appIds = new HashSet<>();
        for (ApplicationClient client : clients) {
            if (client != null && StringUtils.isNotBlank(client.getAppId())) {
                appIds.add(client.getAppId());
            }
        }
        Map<String, Application> applications = applications(appIds);
        List<UserAuthorizationClientSnapshot> result = new ArrayList<>(clients.size());
        for (ApplicationClient client : clients) {
            Application application = client == null ? null : applications.get(client.getAppId());
            UserAuthorizationClientSnapshot snapshot = credentialRevocationSnapshot(application, client, tenantId);
            if (snapshot != null) {
                result.add(snapshot);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<UserAuthorizationClientSnapshot> findByRegisteredClientId(String registeredClientId) {
        if (StringUtils.isBlank(registeredClientId)) {
            return Optional.empty();
        }
        ApplicationClient client = applicationClientRepository.getByAppId(registeredClientId);
        if (client == null) {
            return Optional.empty();
        }
        Application application = StringUtils.isBlank(client.getAppId())
                ? null
                : applicationRepository.getByAppId(client.getAppId());
        return Optional.ofNullable(snapshot(application, client, client.getTenantId()));
    }

    /**
     * 按应用 ID 集合构建应用索引
     *
     * @param appIds 应用 ID 集合
     * @return 应用 ID 到应用实体的映射
     */
    private Map<String, Application> applications(Set<String> appIds) {
        if (appIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Application> applications = applicationRepository.listByAppIdList(new ArrayList<>(appIds));
        Map<String, Application> result = new HashMap<>(applications.size());
        for (Application application : applications) {
            if (application != null && StringUtils.isNotBlank(application.getAppId())) {
                result.put(application.getAppId(), application);
            }
        }
        return result;
    }

    /**
     * 构造通过可用性与租户归属校验的授权目标快照
     *
     * @param application      应用实体
     * @param client           应用客户端实体
     * @param expectedTenantId 期望租户 ID
     * @return 有效快照；任一校验失败时返回 {@code null}
     */
    private UserAuthorizationClientSnapshot snapshot(Application application,
                                                     ApplicationClient client,
                                                     String expectedTenantId) {
        if (application == null || client == null
                || !Boolean.TRUE.equals(application.getStatus())
                || !Boolean.TRUE.equals(client.getAvailable())
                || !StringUtils.equals(expectedTenantId, application.getTenantId())
                || !StringUtils.equals(expectedTenantId, client.getTenantId())) {
            return null;
        }
        return new UserAuthorizationClientSnapshot(client.getAppId(), application.getAppName(),
                client.getTenantId());
    }

    /**
     * 构造凭证撤销目标快照。
     *
     * <p>撤销场景不过滤应用与客户端启停状态，但继续要求两者均未删除且租户归属一致，
     * 防止跨租户撤销。</p>
     *
     * @param application      应用实体
     * @param client           应用客户端实体
     * @param expectedTenantId 期望租户 ID
     * @return 可撤销目标快照；校验失败时返回 {@code null}
     */
    private UserAuthorizationClientSnapshot credentialRevocationSnapshot(Application application,
                                                                         ApplicationClient client,
                                                                         String expectedTenantId) {
        if (application == null || client == null
                || !StringUtils.equals(expectedTenantId, application.getTenantId())
                || !StringUtils.equals(expectedTenantId, client.getTenantId())) {
            return null;
        }
        return new UserAuthorizationClientSnapshot(client.getAppId(), application.getAppName(),
                client.getTenantId());
    }
}
