package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapDefaultVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPreviewVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapTemplateVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.RandomValueUtil;
import org.springframework.stereotype.Service;

/**
 * 新租户初始化计划服务。
 *
 * <p>负责构建安全默认契约、预览契约，并将请求参数合并到强类型计划。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@RequiredArgsConstructor
public class TenantBootstrapPlanService {

    private static final Set<String> FORBIDDEN_HOSTS = new java.util.HashSet<>(java.util.Arrays.asList(
            "localhost", "127.0.0.1", "0.0.0.0", "::1", "[::1]"));

    private final TenantBootstrapPlanLoader planLoader;
    private final com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification clientSpecification;

    /**
     * 查询新租户初始化默认模板。
     *
     * @return 默认模板摘要
     */
    public TenantBootstrapDefaultVO defaultPlan() {
        TenantBootstrapPlan plan = planLoader.load();
        return TenantBootstrapDefaultVO.builder()
                .adminUsername(plan.getAdmin().getUsername())
                .applications(plan.getApplications().stream()
                        .map(item -> new TenantBootstrapApplicationDTO()
                                .setAppType(item.getAppType())
                                .setAppName(StringUtils.EMPTY)
                                .setDescribe(StringUtils.EMPTY)
                                .setRedirectUri(StringUtils.EMPTY)
                                .setLogoutRedirectUri(StringUtils.EMPTY)
                                .setAppUrl(StringUtils.EMPTY))
                        .collect(Collectors.toList()))
                .templates(templateSummaries(plan))
                .roleGroupCount(plan.getRoleGroups().size())
                .organizationGroupCount(plan.getOrganizationGroups().size())
                .stationGroupCount(plan.getStationGroups().size())
                .build();
    }

    /**
     * 预览新租户初始化契约。
     *
     * @param request 租户初始化请求
     * @return 初始化预览结果
     */
    public TenantBootstrapPreviewVO preview(TenantInfoSaveDTO request) {
        TenantBootstrapPlan plan = prepare(request);
        return TenantBootstrapPreviewVO.builder()
                .tenantId(request.getTenantId())
                .tenantName(request.getName())
                .adminUsername(plan.getAdmin().getUsername())
                .applications(plan.getApplications().stream()
                        .map(item -> new TenantBootstrapApplicationDTO()
                                .setAppType(item.getBootstrapGroup())
                                .setAppName(item.getAppName())
                                .setAppUrl(item.getAppUrl())
                                .setDescribe(item.getDescribe())
                                .setRedirectUri(item.getRedirectUri())
                                .setLogoutRedirectUri(item.getLogoutRedirectUri()))
                        .collect(Collectors.toList()))
                .templates(templateSummaries(plan))
                .roleCount(initialRoleCount(plan))
                .ossEnabled(request.getOss() != null && Boolean.TRUE.equals(request.getOss().getEnabled())
                        && CollectionUtils.isNotEmpty(request.getOss().getBindings()))
                .build();
    }

    private int initialRoleCount(TenantBootstrapPlan plan) {
        Set<String> roleCodes = Stream.concat(Stream.of(plan.getMasterRole()), plan.getRoles().stream())
                .map(Role::getCode).collect(Collectors.toSet());
        // 登录策略初始化会补齐公开注册默认角色，预览必须包含这一项。
        roleCodes.add(UserTypeEnum.PUBLIC_REGISTRATION_ROLE_CODE);
        return roleCodes.size();
    }

    /**
     * 合并请求参数并准备可执行的初始化计划。
     *
     * @param request 租户初始化请求
     * @return 校验后的初始化计划
     */
    public TenantBootstrapPlan prepare(TenantInfoSaveDTO request) {
        ArgumentAssert.notNull(request.getAdmin(), "租户管理员初始化配置不能为空");
        ArgumentAssert.notBlank(request.getName(), "租户名称不能为空");
        ArgumentAssert.notEmpty(request.getApplications(), "租户应用初始化配置不能为空");
        validatePassword(request.getAdmin().getPassword());

        TenantBootstrapPlan plan = planLoader.load();
        plan.getAdmin().setUsername(request.getAdmin().getUsername());
        plan.getAdmin().setPassword(request.getAdmin().getPassword());
        plan.getAdmin().setPhoneNumber(RandomValueUtil.getTelephone());

        Map<String, TenantBootstrapApplicationDTO> requestApplications = request.getApplications().stream()
                .collect(Collectors.toMap(TenantBootstrapApplicationDTO::getAppType, Function.identity(),
                        (left, right) -> {
                            throw new IllegalArgumentException("初始化应用类型重复");
                        }));
        // 应用行以向导请求为权威：模板应用仅提供初始行与缺省描述；允许新增应用（类型不可重复）
        Map<String, ApplicationSaveDTO> templateDefaults = plan.getApplications().stream()
                .collect(Collectors.toMap(item -> StringUtils.lowerCase(item.getAppType()), Function.identity(), (left, right) -> left));

        java.util.List<ApplicationSaveDTO> configuredApplications = new java.util.ArrayList<>();
        for (TenantBootstrapApplicationDTO requestApplication : request.getApplications()) {
            ApplicationSaveDTO application = new ApplicationSaveDTO();
            String appUrl = StringUtils.trimToNull(requestApplication.getAppUrl());
            validateApplicationUrl(appUrl);
            ArgumentAssert.notBlank(requestApplication.getAppName(), "应用名称不能为空");
            ArgumentAssert.notBlank(requestApplication.getRedirectUri(), "登录回调不能为空");
            ArgumentAssert.notBlank(requestApplication.getLogoutRedirectUri(), "注销回调不能为空");
            clientSpecification.validateCallbackUris(requestApplication.getRedirectUri());
            clientSpecification.validateCallbackUris(requestApplication.getLogoutRedirectUri());
            application.setTenantId(request.getTenantId());
            application.setBootstrapGroup(StringUtils.lowerCase(requestApplication.getAppType()));
            // Q1 裁决：appType 是用户选择并实际落库的应用类型，与 bootstrapGroup/preview 展示一致，不再强制 server。
            application.setAppType(application.getBootstrapGroup());
            application.setRequestKey(RequestKeyDeriver.branchRequestKey(
                    request.getRequestKey(), application.getBootstrapGroup()));
            ApplicationSaveDTO templateDefault = templateDefaults.get(application.getBootstrapGroup());
            application.setAppName(requestApplication.getAppName().trim());
            application.setDescribe(StringUtils.defaultIfBlank(requestApplication.getDescribe(),
                    templateDefault == null ? null : templateDefault.getDescribe()));
            application.setRedirectUri(requestApplication.getRedirectUri());
            application.setLogoutRedirectUri(requestApplication.getLogoutRedirectUri());
            application.setAppUrl(appUrl);
            application.setStatus(Boolean.TRUE);
            configuredApplications.add(application);
        }
        plan.setApplications(configuredApplications);
        return plan;
    }

    private List<TenantBootstrapTemplateVO> templateSummaries(TenantBootstrapPlan plan) {
        Map<String, Long> fieldCounts = plan.getTemplateFields().stream()
                .collect(Collectors.groupingBy(item -> StringUtils.defaultString(item.getTemplateCode()),
                        Collectors.counting()));
        return plan.getTemplates().stream()
                .map(template -> TenantBootstrapTemplateVO.builder()
                        .templateCode(template.getTemplateCode())
                        .templateName(template.getTemplateName())
                        .fieldCount(fieldCounts.getOrDefault(template.getTemplateCode(), 0L).intValue())
                        .build())
                .collect(Collectors.toList());
    }

    private void validatePassword(String password) {
        ArgumentAssert.notBlank(password, "管理员初始密码不能为空");
        ArgumentAssert.isTrue(password.length() >= 12, "管理员初始密码至少12位");
        ArgumentAssert.isTrue(password.chars().anyMatch(Character::isUpperCase)
                        && password.chars().anyMatch(Character::isLowerCase)
                        && password.chars().anyMatch(Character::isDigit)
                        && password.chars().anyMatch(value -> !Character.isLetterOrDigit(value)),
                "管理员初始密码必须包含大小写字母、数字和特殊字符");
    }

    private void validateApplicationUrl(String appUrl) {
        ArgumentAssert.notBlank(appUrl, "应用访问地址不能为空");
        URL url;
        try {
            url = new URL(appUrl);
        } catch (MalformedURLException ex) {
            throw new IllegalArgumentException("应用访问地址格式不正确");
        }
        ArgumentAssert.isTrue(("http".equals(url.getProtocol()) || "https".equals(url.getProtocol()))
                && StringUtils.isNotBlank(url.getHost()), "应用访问地址格式不正确");
        String host = StringUtils.lowerCase(url.getHost());
        ArgumentAssert.isTrue(!FORBIDDEN_HOSTS.contains(host) && !host.startsWith("127.") && !host.endsWith(".localhost"),
                "应用访问地址不允许使用本机地址");
    }
}
