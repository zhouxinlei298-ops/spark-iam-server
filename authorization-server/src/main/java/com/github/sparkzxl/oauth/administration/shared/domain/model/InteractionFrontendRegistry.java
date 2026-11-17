package com.github.sparkzxl.oauth.administration.shared.domain.model;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;

import java.net.URI;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * <p>部署级交互页前端登记表。</p>
 *
 * <p>登记表只描述页面落点，不表达认证方式能力。默认前端 origin 必须等于部署 browser origin；
 * 发布绑定必须同时满足登记 ACTIVE 与页面支持，否则 fail-closed，不得回退默认前端。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Slf4j
public class InteractionFrontendRegistry {

    private static final String APP_ID_PATTERN = "[a-z][a-z0-9-]{0,63}";
    private static final String V1_CONTRACT = "v1";
    private static final String TENANT_PLACEHOLDER = "{tenant}";
    /**
     * 受控异常页的默认路径：登记项未声明 {@code error-path} 时使用。
     *
     * <p>路径不再写死在解析逻辑里：每个登记前端可以声明自己的异常页路径（{@code spark.iam.interaction-frontends.frontends[].error-path}），
     * 以免"异常页只在某个前端存在"时把用户送到不存在的页面。</p>
     *
     * <p>与前端路由族命名一致：无租户公共页走 {@code /auth/**}，租户页走 {@code /tenant/:tenant/auth/**}。
     * 异常页必须能在**租户未知**时渲染（未登记 client、绑定未发布、交互记录已过期），因此不带租户段。</p>
     */
    private static final String DEFAULT_ERROR_PATH = "/auth/error";
    private static final String ERROR_CODE_PATTERN = "[a-z][a-z0-9_]{0,63}";
    private static final String ERROR_FALLBACK_CODE = "server_error";
    private static final String SAFE_PATH_PATTERN = "/[A-Za-z0-9._~-]+(?:/[A-Za-z0-9._~-]+)*";
    private static final String SAFE_HASH_ROUTE_PATTERN = "/[A-Za-z0-9._~-]+(?:/[A-Za-z0-9._~-]+)*";

    private final DeploymentContract contract;
    private final Map<String, Frontend> frontends;
    private final String defaultAppId;

    /**
     * 创建前端登记表。
     *
     * @param contract            部署契约
     * @param defaultAppId        默认前端 appId
     * @param configuredFrontends Nacos 登记项
     */
    public InteractionFrontendRegistry(DeploymentContract contract, String defaultAppId,
                                       Collection<Frontend> configuredFrontends) {
        if (contract == null) {
            throw new IllegalArgumentException("deployment contract is required");
        }
        this.contract = contract;
        this.defaultAppId = requireAppId(defaultAppId);
        Map<String, Frontend> values = new LinkedHashMap<>();
        for (Frontend frontend : configuredFrontends) {
            validate(frontend);
            if (values.putIfAbsent(frontend.getAppId(), frontend) != null) {
                throw new IllegalArgumentException("interaction frontend app ID is duplicated: " + frontend.getAppId());
            }
        }
        this.frontends = Collections.unmodifiableMap(values);
        Frontend defaultFrontend = this.frontends.get(this.defaultAppId);
        if (defaultFrontend == null || !defaultFrontend.isActive()) {
            throw new IllegalArgumentException("interaction frontend default-app-id must refer to an ACTIVE entry");
        }
        if (!contract.browserOrigin().toString().equals(defaultFrontend.getOrigin().toString())) {
            throw new IllegalArgumentException(
                    "interaction frontend default origin must equal spark.iam.deployment.browser-origin");
        }
    }

    /**
     * 解析页面 URL。
     *
     * @param binding 租户绑定；未绑定时为空
     * @param tenant  租户标识
     * @param page    页面
     * @return 绝对页面 URL
     */
    public URI pageUrl(TenantFrontendBindingSnapshot binding, String tenant, InteractionPage page) {
        requireTenant(tenant);
        if (page == null) {
            throw new IllegalArgumentException("interaction page is required");
        }
        Frontend frontend = binding == null ? defaultFrontend() : resolve(binding, page);
        String pagePath = frontend.getPagePaths().get(page);
        if (pagePath == null) {
            log.error("interaction page is unsupported by frontend: tenantId={}, appId={}, page={}",
                    tenant, frontend.getAppId(), page.routeName());
            throw new IllegalStateException("interaction page is unsupported by frontend: appId="
                    + frontend.getAppId() + ", page=" + page.routeName());
        }
        String basePath = frontend.getBasePath();
        String path = "/".equals(basePath)
                ? pagePath : basePath.replace(TENANT_PLACEHOLDER, tenant) + pagePath;
        return frontend.getOrigin().resolve(path).normalize();
    }

    /**
     * 管理台只读展示项。
     *
     * @return 登记项快照
     */
    public java.util.List<Frontend> list() {
        return java.util.Collections.unmodifiableList(new java.util.ArrayList<>(frontends.values()));
    }

    /**
     * 统一受控 OAuth 异常页地址。
     *
     * <p>异常页由默认前端承载且与租户绑定无关：落点解析失败时，浏览器仍应落到一个能给出友好提示的页面，
     * 而不是协议 JSON 或容器错误页。URL 只携带错误分类码与（已知的）租户标识，提示文案由前端按分类渲染。</p>
     *
     * <p>页面路径取自默认前端登记项的 {@code error-path}（未声明时用 {@link #DEFAULT_ERROR_PATH}），
     * 因此"异常页只在某个前端存在"不会把用户送到不存在的路径。</p>
     *
     * @param errorCode 错误分类码（协议错误码或 Apollo 分类码）
     * @param tenant    已知且合法的租户标识；未知时为空
     * @return 绝对异常页地址
     */
    public URI errorUrl(String errorCode, String tenant) {
        return errorUrl(null, errorCode, tenant);
    }

    /**
     * 指定承载前端的受控 OAuth 异常页地址。
     *
     * <p>调用方已知用户当前所在前端（例如落点解析时已解析出绑定前端）时使用该重载，让异常页落在用户
     * 已经打开的那个前端上；{@code appId} 为空或未登记时回退默认前端。</p>
     *
     * @param appId     承载前端 appId；为空时使用默认前端
     * @param errorCode 错误分类码（协议错误码或 Apollo 分类码）
     * @param tenant    已知且合法的租户标识；未知时为空
     * @return 绝对异常页地址
     */
    public URI errorUrl(String appId, String errorCode, String tenant) {
        String code = errorCode != null && errorCode.matches(ERROR_CODE_PATTERN)
                ? errorCode : ERROR_FALLBACK_CODE;
        Frontend frontend = appId == null ? null : frontends.get(appId.trim());
        if (frontend == null || !frontend.isActive()) {
            frontend = defaultFrontend();
        }
        StringBuilder location = new StringBuilder(frontend.getErrorPath()).append("?error=").append(code);
        if (TenantSlug.isValid(tenant)) {
            location.append("&tenant=").append(tenant);
        }
        return frontend.getOrigin().resolve(location.toString()).normalize();
    }

    /**
     * 查找登记项。
     *
     * @param appId 前端应用ID
     * @return 登记项；未登记返回空
     */
    public java.util.Optional<Frontend> find(String appId) {
        return java.util.Optional.ofNullable(appId == null ? null : frontends.get(appId.trim()));
    }

    /**
     * 判断保存命令的 appId 是否登记。
     *
     * @param appId 前端 appId
     * @return 已登记返回 true
     */
    public boolean contains(String appId) {
        return find(appId).isPresent();
    }

    /**
     * 默认前端 appId。
     *
     * @return 默认 appId
     */
    public String defaultAppId() {
        return defaultAppId;
    }

    private Frontend defaultFrontend() {
        return frontends.get(defaultAppId);
    }

    private Frontend resolve(TenantFrontendBindingSnapshot binding, InteractionPage page) {
        if (binding.getStatus() == TenantFrontendBindingStatus.DISABLED) {
            return defaultFrontend();
        }
        if (binding.getStatus() != TenantFrontendBindingStatus.PUBLISHED) {
            throw new IllegalStateException("tenant interaction frontend binding is not published: tenantId="
                    + binding.getTenantId() + ", status=" + binding.getStatus());
        }
        Frontend frontend = frontends.get(binding.getFrontendAppId());
        if (frontend == null) {
            log.error("tenant interaction frontend is unregistered: tenantId={}, appId={}",
                    binding.getTenantId(), binding.getFrontendAppId());
            throw new IllegalStateException("tenant interaction frontend is unregistered: appId="
                    + binding.getFrontendAppId());
        }
        if (!frontend.isActive()) {
            log.warn("tenant interaction frontend is DRAIN; using default frontend: tenantId={}, appId={}",
                    binding.getTenantId(), binding.getFrontendAppId());
            return defaultFrontend();
        }
        return frontend;
    }

    private void validate(Frontend frontend) {
        if (frontend == null) {
            throw new IllegalArgumentException("interaction frontend entry is required");
        }
        requireAppId(frontend.getAppId());
        if (!isSafeOrigin(frontend.getOrigin())) {
            throw new IllegalArgumentException("interaction frontend origin is untrusted: " + frontend.getAppId());
        }
        if (frontend.getBasePath() == null || !isValidBasePath(frontend.getBasePath())) {
            throw new IllegalArgumentException("interaction frontend base-path is invalid: " + frontend.getAppId());
        }
        if (!V1_CONTRACT.equals(frontend.getContractVersion())) {
            throw new IllegalArgumentException("interaction frontend contract-version must be v1: "
                    + frontend.getAppId());
        }
        if (frontend.getPagePaths().isEmpty()) {
            throw new IllegalArgumentException("interaction frontend pages must not be empty: " + frontend.getAppId());
        }
        if (frontend.getErrorPath() == null || !isValidErrorPath(frontend.getErrorPath())) {
            throw new IllegalArgumentException("interaction frontend error-path is invalid: " + frontend.getAppId());
        }
        for (Map.Entry<InteractionPage, String> page : frontend.getPagePaths().entrySet()) {
            if (page.getKey() == null) {
                throw new IllegalArgumentException("interaction frontend page is unknown: " + frontend.getAppId());
            }
            validatePagePath(frontend.getAppId(), page.getKey(), page.getValue());
        }
    }

    /**
     * 判断登记项 origin 是否为可接受的绝对浏览器 origin。
     *
     * <p>只校验形状：必须是 http(s) 绝对 origin，且不含用户信息、路径、查询与片段，端口合法。
     * 授权服务部署在内网且不对外网暴露，因此登记层不追加 HTTPS 强制；生产建议使用 HTTPS，
     * 由部署侧承担，不再用主机名白名单在这里维护第二套事实来源。</p>
     *
     * @param origin 登记项 origin
     * @return 可接受返回 true
     */
    private static boolean isSafeOrigin(URI origin) {
        if (origin == null || origin.getHost() == null || origin.getUserInfo() != null
                || origin.getQuery() != null || origin.getFragment() != null
                || !("".equals(origin.getRawPath())) || origin.getPort() > 65535) {
            return false;
        }
        String scheme = origin.getScheme();
        return "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme);
    }

    private static void requireTenant(String tenant) {
        if (!TenantSlug.isValid(tenant)) {
            throw new IllegalArgumentException("tenant is not a public tenant slug");
        }
    }

    private static String requireAppId(String appId) {
        if (appId == null || !appId.matches(APP_ID_PATTERN)) {
            throw new IllegalArgumentException("interaction frontend app id is invalid: " + appId);
        }
        return appId;
    }

    private static boolean isValidBasePath(String value) {
        if (value == null || value.length() > 256 || !value.startsWith("/")) {
            return false;
        }
        if ("/".equals(value)) {
            return true;
        }
        if (value.endsWith("/")) {
            return false;
        }
        String[] segments = value.substring(1).split("/", -1);
        boolean tenantPlaceholderFound = false;
        for (String segment : segments) {
            if (TENANT_PLACEHOLDER.equals(segment)) {
                if (tenantPlaceholderFound) {
                    return false;
                }
                tenantPlaceholderFound = true;
                continue;
            }
            if (segment.isEmpty() || !segment.matches("[A-Za-z0-9._~-]+")) {
                return false;
            }
        }
        return true;
    }

    /**
     * 判断受控异常页路径是否合法。
     *
     * <p>只接受 origin 下的绝对路径（不以 {@code /} 结尾、不含查询 / 片段 / 租户占位符），
     * 与其它页面路径保持同一形状约束。</p>
     *
     * @param value 待校验路径
     * @return 合法返回 true
     */
    private static boolean isValidErrorPath(String value) {
        return value != null && isValidRoutedPath(value)
                && !value.contains(TENANT_PLACEHOLDER);
    }

    private static void validatePagePath(String frontendAppId, InteractionPage page, String value) {
        if (!isValidRoutedPath(value)) {
            throw new IllegalArgumentException("interaction frontend page path is invalid: appId="
                    + frontendAppId + ", page=" + page.routeName());
        }
        for (String segment : value.substring(1).split("/")) {
            if ("tenant".equals(segment)) {
                throw new IllegalArgumentException("interaction frontend page path uses reserved tenant segment: appId="
                        + frontendAppId + ", page=" + page.routeName());
            }
        }
    }

    /**
     * 判断页面 / 异常页路径是否合法，并支持前端 hash 路由。
     *
     * <p>普通路径形如 {@code /auth/login}；hash 路径形如 {@code /#/auth/login} 或
     * {@code /auth/#/auth/login}。{@code #} 只能出现一次，且后面必须是完整的 hash 路由；
     * 查询、编码字符与额外片段仍然拒绝，避免把外部输入扩散成不受控 URL。</p>
     *
     * @param value 待校验路径
     * @return 合法返回 true
     */
    private static boolean isValidRoutedPath(String value) {
        if (value == null || value.length() > 256) {
            return false;
        }
        int hashIndex = value.indexOf('#');
        if (hashIndex < 0) {
            return value.matches(SAFE_PATH_PATTERN);
        }
        if (value.indexOf('#', hashIndex + 1) >= 0) {
            return false;
        }
        String pathBeforeHash = value.substring(0, hashIndex);
        String hashRoute = value.substring(hashIndex + 1);
        return ("/".equals(pathBeforeHash) || pathBeforeHash.matches(SAFE_PATH_PATTERN))
                && hashRoute.matches(SAFE_HASH_ROUTE_PATTERN);
    }

    /**
     * 前端登记项。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    @Getter
    public static final class Frontend {

        private final String appId;
        private final URI origin;
        private final String basePath;
        private final String contractVersion;
        private final Map<InteractionPage, String> pagePaths;
        private final String errorPath;
        private final boolean active;

        /**
         * 创建前端登记项。
         *
         * @param appId           前端 appId
         * @param origin          前端 origin
         * @param basePath        页面路径模板；{@code {tenant}} 可选且最多出现一次
         * @param contractVersion 契约版本
         * @param pagePaths       支持页面与前端路径
         * @param active          ACTIVE 返回 true；DRAIN 返回 false
         */
        public Frontend(String appId, URI origin, String basePath, String contractVersion,
                        Map<InteractionPage, String> pagePaths, boolean active) {
            this(appId, origin, basePath, contractVersion, pagePaths, DEFAULT_ERROR_PATH, active);
        }

        /**
         * 创建前端登记项（含自定义受控异常页路径）。
         *
         * @param appId           前端 appId
         * @param origin          前端 origin
         * @param basePath        页面路径模板；{@code {tenant}} 可选且最多出现一次
         * @param contractVersion 契约版本
         * @param pagePaths       支持页面与前端路径
         * @param errorPath       受控异常页路径；空白时使用 {@link #DEFAULT_ERROR_PATH}
         * @param active          ACTIVE 返回 true；DRAIN 返回 false
         */
        public Frontend(String appId, URI origin, String basePath, String contractVersion,
                        Map<InteractionPage, String> pagePaths, String errorPath, boolean active) {
            this.appId = appId;
            this.origin = origin;
            this.basePath = basePath;
            this.contractVersion = contractVersion;
            this.pagePaths = pagePaths == null ? Collections.<InteractionPage, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(pagePaths));
            this.errorPath = errorPath == null || errorPath.trim().isEmpty()
                    ? DEFAULT_ERROR_PATH : errorPath.trim();
            this.active = active;
        }
    }
}
