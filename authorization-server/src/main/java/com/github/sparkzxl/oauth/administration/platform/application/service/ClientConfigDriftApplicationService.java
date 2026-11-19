package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientAdmissionValidator;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentIssuerAddresses;
import com.github.sparkzxl.oauth.administration.authentication.domain.model.TenantPasskeyWebAuthnPolicy;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * <p>
 * 客户端配置漂移体检与一次性修复应用服务
 * </p>
 * <p>
 * 只读体检跨越全部租户逐行判定；判定复用运行期同一套规则（{@link ApplicationClientAdmissionValidator}
 * → {@code ApolloClientSpecification.rejectionReason}），不另写第二套判断。修复分两步：`plan` 为
 * dry-run，返回逐行旧值→新值与计划指纹；`apply` 必须携带该指纹，指纹不匹配即拒绝。目标值必须可由同一协议或登记规则唯一确定，接口不接受前端传入任意域名；需要人工判断归属的行标记为 {@code BLOCKED}，
 * 永不自动改写。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Slf4j
@Service
public class ClientConfigDriftApplicationService {

    private static final String FIELD_REDIRECT_URI = "redirect_uri";
    private static final String FIELD_LOGOUT_REDIRECT_URI = "logout_redirect_uri";
    private static final String FIELD_PASSKEY_ROW = "tenant_passkey_config.row";
    private static final String FIELD_PASSKEY_RP_ID = "tenant_passkey_config.rp_id";
    private static final String FIELD_PASSKEY_ORIGINS = "tenant_passkey_config.origins";
    private static final String FIELD_DEPLOYMENT_ISSUER = "issuer";

    private final TenantInfoRepository tenantInfoRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationClientRepository applicationClientRepository;
    private final TenantPasskeyConfigRepository passkeyConfigRepository;
    private final PasskeyCredentialRepository passkeyCredentialRepository;
    private final ApplicationClientAdmissionValidator admissionValidator;
    private final DeploymentIssuerAddresses issuerAddresses;
    private final CacheService cacheService;
    private final String serverIssuer;
    private final RequestContextScope requestContextScope;

    /**
     * 创建客户端配置漂移应用服务
     *
     * @param tenantInfoRepository        租户仓储
     * @param applicationRepository       应用仓储
     * @param applicationClientRepository 客户端配置仓储
     * @param passkeyConfigRepository     租户PasskeyRP配置仓储
     * @param passkeyCredentialRepository Passkey 凭据仓储
     * @param admissionValidator          准入校验器（与运行期同一套规则）
     * @param issuerAddresses             只读部署 issuer 视图
     * @param cacheService                缓存服务
     * @param requestContextScope         请求上下文作用域端口（体检需要临时切到目标租户）
     */
    public ClientConfigDriftApplicationService(TenantInfoRepository tenantInfoRepository,
                                               ApplicationRepository applicationRepository,
                                               ApplicationClientRepository applicationClientRepository,
                                               TenantPasskeyConfigRepository passkeyConfigRepository,
                                               PasskeyCredentialRepository passkeyCredentialRepository,
                                               ApplicationClientAdmissionValidator admissionValidator,
                                               DeploymentIssuerAddresses issuerAddresses,
                                               CacheService cacheService,
                                               RequestContextScope requestContextScope) {
        this.tenantInfoRepository = tenantInfoRepository;
        this.applicationRepository = applicationRepository;
        this.applicationClientRepository = applicationClientRepository;
        this.passkeyConfigRepository = passkeyConfigRepository;
        this.passkeyCredentialRepository = passkeyCredentialRepository;
        this.admissionValidator = admissionValidator;
        this.issuerAddresses = issuerAddresses;
        this.cacheService = cacheService;
        this.requestContextScope = requestContextScope;
        // 端点 issuer 比对使用部署契约的唯一 canonical issuer。
        this.serverIssuer = normalizeIssuer(issuerAddresses.getDeploymentIssuer());
    }

    /**
     * 跨租户只读体检
     *
     * @return 逐行判定明细与汇总计数
     */
    public ClientConfigDriftScanResult scan() {
        List<ClientConfigDriftItem> items = new ArrayList<>(deploymentIssuerItems());
        for (TenantInfo tenant : tenantInfoRepository.list()) {
            if (tenant == null || StringUtils.isBlank(tenant.getTenantId())) {
                continue;
            }
            items.addAll(tenantItems(tenant.getTenantId()));
        }
        ClientConfigDriftScanResult result = new ClientConfigDriftScanResult().setItems(items);
        result.setOkCount(count(items, ClientConfigDriftVerdict.OK));
        result.setDriftCount(count(items, ClientConfigDriftVerdict.DRIFT));
        result.setBlockedCount(count(items, ClientConfigDriftVerdict.BLOCKED));
        return result;
    }

    /**
     * 生成 dry-run 修复计划
     *
     * @param request 只包含要修的漂移类别
     * @return 逐行变更清单与计划指纹
     */
    public ClientConfigDriftPlan plan(ClientConfigDriftRequest request) {
        Set<ClientConfigDriftCategory> categories = categories(request);
        List<ClientConfigDriftItem> items = scan().getItems();
        List<ClientConfigDriftChange> changes = items.stream()
                .filter(item -> item.getVerdict() == ClientConfigDriftVerdict.DRIFT)
                .filter(ClientConfigDriftItem::isAutoFixable)
                .filter(item -> categories.contains(item.getCategory()))
                .map(ClientConfigDriftApplicationService::toChange)
                .sorted(Comparator.comparing(ClientConfigDriftChange::getCategory)
                        .thenComparing(ClientConfigDriftChange::getTenantId, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(ClientConfigDriftChange::getAppId, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(ClientConfigDriftChange::getField))
                .collect(Collectors.toList());
        List<ClientConfigDriftItem> blocked = items.stream()
                .filter(item -> item.getVerdict() == ClientConfigDriftVerdict.BLOCKED)
                .collect(Collectors.toList());
        return new ClientConfigDriftPlan()
                .setChanges(changes)
                .setBlocked(blocked)
                .setFingerprint(fingerprint(changes));
    }

    /**
     * 按计划指纹执行修复
     *
     * @param request 计划指纹与类别
     * @return 逐行执行结果；失败项不阻断其余项
     * @throws IllegalArgumentException 指纹缺失或不匹配时抛出
     */
    public ClientConfigDriftApplyResult apply(ClientConfigDriftApplyRequest request) {
        if (request == null || StringUtils.isBlank(request.getFingerprint())) {
            throw new IllegalArgumentException("缺少计划指纹，请先生成计划");
        }
        ClientConfigDriftPlan plan = plan(new ClientConfigDriftRequest().setCategories(request.getCategories()));
        if (!Objects.equals(plan.getFingerprint(), request.getFingerprint().trim())) {
            throw new IllegalArgumentException("计划指纹不匹配，环境已变化，请重新生成计划");
        }
        ClientConfigDriftApplyResult result = new ClientConfigDriftApplyResult()
                .setFingerprint(plan.getFingerprint());
        for (ClientConfigDriftChange change : plan.getChanges()) {
            result.getRows().add(applyOne(change));
        }
        result.setAppliedCount((int) result.getRows().stream()
                .filter(ClientConfigDriftRowResult::isSuccess).count());
        result.setFailedCount(result.getRows().size() - result.getAppliedCount());
        return result;
    }

    private List<ClientConfigDriftItem> tenantItems(String tenantId) {
        List<ClientConfigDriftItem> items = new ArrayList<>();
        for (Application application : withTenantContext(tenantId, () -> applicationRepository.list())) {
            if (application == null || StringUtils.isBlank(application.getAppId())) {
                continue;
            }
            ApplicationClient client = withTenantContext(tenantId,
                    () -> applicationClientRepository.getByAppId(application.getAppId()));
            items.addAll(clientItems(application, client));
        }
        items.addAll(passkeyItems(tenantId));
        return items;
    }

    private List<ClientConfigDriftItem> clientItems(Application application, ApplicationClient client) {
        if (client == null || !containsAuthorizationCode(client.getGrantTypes())) {
            return Collections.emptyList();
        }
        String tenantId = application.getTenantId();
        String appId = application.getAppId();
        List<ClientConfigDriftItem> items = new ArrayList<>();
        Optional<String> rejection = admissionValidator.rejectionReason(application, client);
        if (!rejection.isPresent()) {
            items.add(item(ClientConfigDriftCategory.REDIRECT_URI, tenantId, appId, FIELD_REDIRECT_URI,
                    client.getRedirectUri(), ClientConfigDriftVerdict.OK, null, false, "准入通过"));
            if (StringUtils.isNotBlank(client.getLogoutRedirectUri())) {
                items.add(item(ClientConfigDriftCategory.REDIRECT_URI, tenantId, appId, FIELD_LOGOUT_REDIRECT_URI,
                        client.getLogoutRedirectUri(), ClientConfigDriftVerdict.OK, null, false, "准入通过"));
            }
            return items;
        }
        items.add(item(ClientConfigDriftCategory.REDIRECT_URI, tenantId, appId, FIELD_REDIRECT_URI,
                client.getRedirectUri(), ClientConfigDriftVerdict.BLOCKED, null, false,
                "客户端协议准入拒绝，需人工修正：" + rejection.get()));
        return items;
    }

    private List<ClientConfigDriftItem> passkeyItems(String tenantId) {
        TenantPasskeyConfig config = passkeyConfigRepository.findByTenantId(tenantId).orElse(null);
        if (config == null) {
            return Collections.singletonList(item(ClientConfigDriftCategory.PASSKEY_RP, tenantId, null,
                    FIELD_PASSKEY_ROW, null, ClientConfigDriftVerdict.BLOCKED, null, false,
                    "缺少 tenant_passkey_config；请人工导入该租户的 rp_id 与 origins"));
        }
        if (!Boolean.TRUE.equals(config.getEnabled())) {
            return Collections.emptyList();
        }
        Set<String> origins = splitOrigins(config.getOrigins());
        String invalid = TenantPasskeyWebAuthnPolicy.invalidReason(config.getRpId(), origins).orElse(null);
        if (invalid == null) {
            List<ClientConfigDriftItem> items = new ArrayList<>();
            items.add(item(ClientConfigDriftCategory.PASSKEY_RP, tenantId, null, FIELD_PASSKEY_RP_ID,
                    config.getRpId(), ClientConfigDriftVerdict.OK, null, false, "符合 WebAuthn RP ID 规则"));
            items.add(item(ClientConfigDriftCategory.PASSKEY_RP, tenantId, null, FIELD_PASSKEY_ORIGINS,
                    config.getOrigins(), ClientConfigDriftVerdict.OK, null, false, "符合 WebAuthn origin 规则"));
            return items;
        }
        return Collections.singletonList(item(ClientConfigDriftCategory.PASSKEY_RP, tenantId, null,
                FIELD_PASSKEY_ROW, config.getRpId() + "," + config.getOrigins(),
                ClientConfigDriftVerdict.BLOCKED, null, false,
                "WebAuthn 配置非法且业务目标只能人工确认：" + invalid));
    }

    private List<ClientConfigDriftItem> deploymentIssuerItems() {
        List<ClientConfigDriftItem> items = new ArrayList<>();
        items.add(deploymentIssuerItem("spark.iam.deployment.issuer", serverIssuer));
        items.add(deploymentIssuerItem("spark-iam.authorization-server.issuer", issuerAddresses.getSparkIamIssuer()));
        return items;
    }

    private ClientConfigDriftItem deploymentIssuerItem(String field, String value) {
        if (issuerAddresses.getDeploymentIssuer().equals(value)) {
            return item(ClientConfigDriftCategory.DEPLOYMENT_ISSUER, null, null, field, value,
                    ClientConfigDriftVerdict.OK, null, false, "与部署主域同域");
        }
        return item(ClientConfigDriftCategory.DEPLOYMENT_ISSUER, null, null, field, value,
                ClientConfigDriftVerdict.DRIFT, issuerAddresses.getDeploymentIssuer(), false,
                "部署配置（Nacos）需人工修改，本接口不写部署配置");
    }

    private ClientConfigDriftRowResult applyOne(ClientConfigDriftChange change) {
        ClientConfigDriftRowResult row = new ClientConfigDriftRowResult()
                .setCategory(change.getCategory())
                .setTenantId(change.getTenantId())
                .setAppId(change.getAppId())
                .setField(change.getField())
                .setNewValue(change.getNewValue());
        try {
            withTenantContext(change.getTenantId(), () -> {
                switch (change.getCategory()) {
                    case REDIRECT_URI:
                        return updateRedirectUri(change);
                    case PASSKEY_RP:
                        return updatePasskeyConfig(change);
                    default:
                        throw new IllegalStateException("该类别的目标值不可自动改写");
                }
            });
            evictCaches(change);
            return row.setSuccess(true);
        } catch (RuntimeException exception) {
            log.error("client config drift apply failed: category={}, tenantId={}, appId={}, field={}",
                    change.getCategory(), change.getTenantId(), change.getAppId(), change.getField(), exception);
            return row.setSuccess(false).setMessage(exception.getMessage());
        }
    }

    private Boolean updateRedirectUri(ClientConfigDriftChange change) {
        ApplicationClient client = applicationClientRepository.getByAppId(change.getAppId());
        if (client == null) {
            throw new IllegalStateException("客户端配置不存在");
        }
        if (FIELD_LOGOUT_REDIRECT_URI.equals(change.getField())) {
            client.setLogoutRedirectUri(change.getNewValue());
        } else {
            client.setRedirectUri(change.getNewValue());
        }
        return applicationClientRepository.updateById(client);
    }

    private Boolean updatePasskeyConfig(ClientConfigDriftChange change) {
        TenantPasskeyConfig config = passkeyConfigRepository.findByTenantId(change.getTenantId()).orElse(null);
        if (FIELD_PASSKEY_ROW.equals(change.getField()) || config == null) {
            TenantPasskeyConfig seeded = new TenantPasskeyConfig()
                    .setTenantId(change.getTenantId())
                    .setEnabled(false)
                    .setRpId("")
                    .setOrigins("")
                    .setVersion(0);
            return passkeyConfigRepository.save(seeded);
        }
        if (FIELD_PASSKEY_RP_ID.equals(change.getField())) {
            config.setRpId(change.getNewValue());
        } else {
            config.setOrigins(change.getNewValue());
        }
        return passkeyConfigRepository.updateById(config);
    }

    private void evictCaches(ClientConfigDriftChange change) {
        if (StringUtils.isNotBlank(change.getAppId())) {
            cacheService.del(CacheKeyDefinition.APPLICATION_APP_ID + ":" + change.getAppId());
        }
        if (StringUtils.isNotBlank(change.getTenantId())) {
            cacheService.scanUnlink(CacheKeyDefinition.TENANT_PASSKEY_RP_CONFIG
                    + ":" + change.getTenantId() + ":*");
        }
    }

    private String blockedReason(Application application, ApplicationClient client) {
        String applicationType = StringUtils.defaultString(application.getAppType()).toLowerCase(Locale.ROOT);
        if (!Arrays.asList("server", "pc", "app", "wap").contains(applicationType)) {
            return "应用类型为 " + application.getAppType() + "，缺少自动改写语义，需人工确认";
        }
        Set<String> redirectUris = split(client.getRedirectUri());
        if (redirectUris.size() > 1) {
            return "存在多条回调地址，无法判断应保留哪一条，需人工确认";
        }
        boolean hasRedirect = !redirectUris.isEmpty();
        boolean hasLogout = !split(client.getLogoutRedirectUri()).isEmpty();
        if (hasLogout && !hasRedirect) {
            return "logout_redirect_uri 与回调地址不成对，需人工确认";
        }
        return null;
    }

    private static Set<ClientConfigDriftCategory> categories(ClientConfigDriftRequest request) {
        if (request == null || request.getCategories() == null || request.getCategories().isEmpty()) {
            return new LinkedHashSet<>(Arrays.asList(ClientConfigDriftCategory.values()));
        }
        Set<ClientConfigDriftCategory> categories = new LinkedHashSet<>();
        for (String value : request.getCategories()) {
            categories.add(ClientConfigDriftCategory.from(value)
                    .orElseThrow(() -> new IllegalArgumentException("未知的漂移类别")));
        }
        return categories;
    }

    private static ClientConfigDriftChange toChange(ClientConfigDriftItem item) {
        return new ClientConfigDriftChange()
                .setCategory(item.getCategory())
                .setTenantId(item.getTenantId())
                .setAppId(item.getAppId())
                .setField(item.getField())
                .setOldValue(item.getCurrentValue())
                .setNewValue(item.getTargetValue());
    }

    private static ClientConfigDriftItem item(ClientConfigDriftCategory category, String tenantId, String appId,
                                              String field, String currentValue, ClientConfigDriftVerdict verdict,
                                              String targetValue, boolean autoFixable, String reason) {
        return new ClientConfigDriftItem()
                .setCategory(category)
                .setTenantId(tenantId)
                .setAppId(appId)
                .setField(field)
                .setCurrentValue(currentValue)
                .setVerdict(verdict)
                .setTargetValue(targetValue)
                .setSuggestedAction(suggestedAction(verdict, autoFixable))
                .setAutoFixable(autoFixable)
                .setReason(reason);
    }

    /**
     * 派生逐行建议动作。
     *
     * <p>与判定保持一致：可修复漂移指向本页的两步修复流程；部署配置类漂移指向 Nacos 人工修改；
     * BLOCKED 明示本页不自动改写。</p>
     *
     * @param verdict     判定
     * @param autoFixable 是否可自动修复
     * @return 建议动作
     */
    private static String suggestedAction(ClientConfigDriftVerdict verdict, boolean autoFixable) {
        switch (verdict) {
            case OK:
                return "无需处理";
            case DRIFT:
                return autoFixable
                        ? "在运维中心按本类别生成修复计划，核对变更清单后携带指纹执行"
                        : "由运维在 Nacos 修改部署配置后重新体检，本接口不写部署配置";
            default:
                return "人工确认归属后手工处理，本页不自动改写";
        }
    }

    private static int count(List<ClientConfigDriftItem> items, ClientConfigDriftVerdict verdict) {
        return (int) items.stream().filter(item -> item.getVerdict() == verdict).count();
    }

    private static boolean containsAuthorizationCode(String grants) {
        return split(grants).contains(OAuth2Grant.AUTHORIZATION_CODE.value());
    }

    private static Set<String> split(String value) {
        if (StringUtils.isBlank(value)) {
            return Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String item : value.split("[\\s,]+")) {
            if (StringUtils.isNotBlank(item)) {
                values.add(item.trim().toLowerCase(Locale.ROOT));
            }
        }
        return values;
    }

    private static Set<String> splitOrigins(String csv) {
        if (StringUtils.isBlank(csv)) {
            return Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String item : csv.split(",")) {
            if (StringUtils.isNotBlank(item)) {
                values.add(item.trim());
            }
        }
        return values;
    }

    private static String normalizeIssuer(String value) {
        return StringUtils.removeEnd(StringUtils.trimToEmpty(value), "/");
    }

    private static String fingerprint(List<ClientConfigDriftChange> changes) {
        String canonical = changes.stream()
                .map(change -> String.join("|",
                        String.valueOf(change.getCategory()), String.valueOf(change.getTenantId()),
                        String.valueOf(change.getAppId()), String.valueOf(change.getField()),
                        String.valueOf(change.getOldValue()), String.valueOf(change.getNewValue())))
                .collect(Collectors.joining("\n"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte item : digest) {
                hex.append(String.format("%02x", item & 0xff));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 must be available", exception);
        }
    }

    /**
     * 在目标租户上下文中执行体检动作；租户为空时沿用当前上下文，与迁移前判定一致。
     *
     * @param tenantId 目标租户
     * @param action   待执行动作
     * @param <T>      返回类型
     * @return 动作返回值
     */
    private <T> T withTenantContext(String tenantId, Supplier<T> action) {
        if (StringUtils.isBlank(tenantId)) {
            return action.get();
        }
        return requestContextScope.runAsTenant(tenantId, action);
    }
}
