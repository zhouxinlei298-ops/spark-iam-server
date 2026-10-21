package org.apollo.oauth.administration.platform.infrastructure.oss.management;

import com.alibaba.cloud.nacos.NacosConfigManager;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.platform.application.model.DictVO;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetCommand;
import org.apollo.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationScope;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTargetOptions;
import org.apollo.oauth.administration.platform.application.service.DictService;
import org.apollo.oauth.administration.platform.domain.model.oss.OssOptionDictionaryEnum;
import org.apollo.oauth.administration.platform.domain.model.oss.OssTenantScopeEnum;
import org.apollo.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.apollo.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import org.apollo.oauth.administration.platform.infrastructure.oss.secret.OssCredentials;
import org.apollo.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import org.springframework.core.env.Environment;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 部署目标与加密凭据存储；原始凭据不进入数据库、快照或日志。
 *
 * @author zhouxinlei
 * @see OssManagementEnvironment
 * @since 2026-10-07
 */
@RequiredArgsConstructor
public class OssManagementEnvironmentAdapter implements OssManagementEnvironment {

    private final ApolloOssProperties properties;

    private final NacosConfigManager manager;

    private final Environment deployment;

    private final TenantInfoRepository tenants;

    private final DictService ossOptionDictionaries;

    private final OssSealedCredentialStore credentialStore;

    /**
     * 读取当前环境的受控发布目标。
     *
     * @return 当前环境的受控发布目标
     */
    public OssPublicationTargetDefinition target() {
        ApolloOssProperties.Runtime settings = properties.getRuntime();
        String namespace = settings.getNamespace() == null ? manager.getNacosConfigProperties().getNamespace() : settings.getNamespace();
        String group = settings.getGroup() == null ? manager.getNacosConfigProperties().getGroup() : settings.getGroup();
        String environment = settings.getEnvironment() == null ? deployment.getProperty("spring.profiles.active") : settings.getEnvironment();
        return new OssPublicationTargetDefinition(
                namespace == null ? "" : namespace, group, settings.getDataId(), environment);
    }

    /**
     * 读取管理面允许选择的环境和目标选项。
     *
     * @return 当前环境允许选择的服务、命名空间、分组及启用租户
     */
    public OssPublicationTargetOptions targetOptions() {
        ApolloOssProperties.Publication publication = properties.getPublication();
        return new OssPublicationTargetOptions(
                deploymentValues(publication.getAllowedNamespaces(), Collections.singletonList(target().getNamespaceId())),
                deploymentValues(publication.getAllowedGroups(), Collections.singletonList(target().getGroupName())),
                dictionaryServiceCodes(),
                tenantOptions());
    }

    /**
     * 读取当前启用租户标识，发布目标只能从该目录选择。
     *
     * @return 排序后的启用租户ID集合
     */
    private List<String> tenantOptions() {
        List<String> values = new ArrayList<>();
        List<TenantInfo> enabledTenants = tenants.list();
        for (TenantInfo tenant : enabledTenants) {
            if (tenant != null
                    && Boolean.TRUE.equals(tenant.getStatus())
                    && tenant.getTenantId() != null
                    && !tenant.getTenantId().trim().isEmpty()) {
                values.add(tenant.getTenantId().trim());
            }
        }
        Collections.sort(values);
        return values;
    }

    /**
     * 读取数据字典中的消费服务目录。
     *
     * @return 数据字典登记的服务编码
     */
    private List<String> dictionaryServiceCodes() {
        return ossOptionDictionaries.listByDataType(OssOptionDictionaryEnum.SERVICE.getType()).stream()
                .map(DictVO::getDataValue)
                .filter(code -> code != null && !code.trim().isEmpty())
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
    }

    private List<String> deploymentValues(List<String> configured, List<String> defaults) {
        return configured == null || configured.isEmpty() ? defaults : configured;
    }

    /**
     * 验证发布目标属于当前允许的环境与服务。
     *
     * @param c 已校验的发布目标变更命令
     */
    public void validateTarget(OssPublicationTargetCommand c) {
        OssPublicationTargetOptions options = targetOptions();
        if (c == null
                || c.getVersion() < 0
                || c.getName() == null
                || c.getName().trim().isEmpty()
                || c.getName().length() > 128
                || !options.getNamespaces().contains(c.getNamespaceId())
                || !options.getGroups().contains(c.getGroupName())
                || !options.getServices().contains(c.getServiceCode())) {
            throw new IllegalArgumentException("发布目标未在部署受控范围内");
        }
        new OssPublicationTargetDefinition(
                c.getNamespaceId(), c.getGroupName(), c.getDataId(), target().getEnvironment());
        if (c.getConfigIds() == null
                || c.getTenantIds() == null
                || c.getConfigIds().size() > 1000
                || c.getTenantIds().size() > 1000
                || new HashSet<>(c.getConfigIds()).size() != c.getConfigIds().size()
                || new HashSet<>(c.getTenantIds()).size() != c.getTenantIds().size()
                || c.getConfigIds().stream().anyMatch(x -> x == null || x <= 0)
                || c.getTenantIds().stream()
                .anyMatch(x -> x == null || !x.matches("[A-Za-z0-9_.-]{1,100}"))
                || !options.getTenants().containsAll(c.getTenantIds())) {
            throw new IllegalArgumentException("目标明细非法");
        }
        new OssPublicationScope(
                1, c.getServiceCode(), c.getTenantScope(), c.getTenantIds(), c.getConfigIds());
        if (c.isEnabled()
                && OssTenantScopeEnum.SELECTED.getCode().equals(c.getTenantScope())
                && c.getTenantIds().isEmpty()) {
            throw new IllegalArgumentException("指定租户目标必须选择租户");
        }
    }

    /**
     * 验证数据平面秘密引用符合保护策略。
     *
     * @param reference 待校验的数据平面凭据保护引用
     */
    public void validateReference(String reference) {
        credentialStore.read(reference);
    }

    /**
     * 将数据平面凭据保存为受保护引用。
     *
     * @param accessKey 待保护保存的数据平面访问标识，仅作为瞬时输入
     * @param secretKey 待保护保存的数据平面秘密，仅作为瞬时输入
     * @return 不包含明文凭据的受保护引用
     */
    public String saveCredentials(String accessKey, String secretKey) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("凭据保存必须在管理事务内");
        }
        if (accessKey == null || secretKey == null || accessKey.length() > 4096 || secretKey.length() > 4096) {
            throw new IllegalArgumentException("凭据参数无效");
        }
        return credentialStore.save(new OssCredentials(accessKey, secretKey));
    }
}
