package org.apollo.oauth.architecture;

import com.baomidou.mybatisplus.annotation.TableName;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 阶段零Architecture基线测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
class PhaseZeroArchitectureBaselineTest {

    @Test
    void controllerBaseRoutesMatchMigrationBaseline() {
        Set<String> actualRoutes = annotatedValues(
                "org.apollo.oauth.interfaces.controller", RestController.class, RequestMapping.class);
        actualRoutes.addAll(annotatedValues(
                "org.apollo.oauth.administration", RestController.class, RequestMapping.class));
        actualRoutes.addAll(annotatedValues(
                "org.apollo.oauth.iam.telemetry", RestController.class, RequestMapping.class));
        assertEquals(expectedControllerBaseRoutes(), actualRoutes);
    }

    @Test
    void persistenceTablesMatchMigrationBaseline() {
        Set<String> actualTables = annotatedValues(
                "org.apollo.oauth.infrastructure.entity", TableName.class, TableName.class);
        actualTables.addAll(annotatedValues("org.apollo.oauth.administration", TableName.class, TableName.class));
        actualTables.addAll(annotatedValues("org.apollo.oauth.protection", TableName.class, TableName.class));
        actualTables.addAll(annotatedValues("org.apollo.oauth.iam.telemetry", TableName.class, TableName.class));
        actualTables.addAll(annotatedValues("org.apollo.oauth.iam.telemetry", TableName.class, TableName.class));
        assertEquals(expectedTables(), actualTables);
    }

    @Test
    void authorizationServerEndpointsMatchMigrationBaseline() {
        AuthorizationServerEndpointSettings settings = AuthorizationServerEndpointSettings.defaults();

        assertEquals(sorted(
                        "/.well-known/jwks.json",
                        "/.well-known/openid-configuration",
                        "/oauth/authorize",
                        "/oauth/authorize/auto",
                        "/oauth/check_session",
                        "/oauth/error",
                        "/oauth/introspect",
                        "/oauth/logout",
                        "/oauth/registration",
                        "/oauth/revoke",
                        "/oauth/token",
                        "/oauth/userinfo"),
                sorted(
                        settings.jwks(),
                        settings.discovery(),
                        settings.authorize(),
                        settings.authorizeAutoApprove(),
                        settings.checkSession(),
                        settings.error(),
                        settings.introspection(),
                        settings.logout(),
                        settings.registration(),
                        settings.revocation(),
                        settings.token(),
                        settings.userInfo()));
    }

    @Test
    void authorizationInteractionPagesStayOutOfTheProtocolEndpointSettings() throws Exception {
        // 页面落点由 AuthorizationInteractionPageResolver 宿主扩展点决定，框架不再提供静态页面配置。
        assertNoMethods(IamAuthorizationServerProperties.Endpoints.class, "getLogin", "getConsent", "getMfa");
        assertNoMethods(IamAuthorizationServerProperties.class, "getPages");
        assertNoMethods(IamAuthorizationServerProperties.Endpoints.class, "getPages");
        assertNoMethods(AuthorizationServerEndpointSettings.class, "login", "consent", "mfa");
        assertNoMethods(AuthorizationServerEndpointSettings.class, "pages");
    }

    private void assertNoMethods(Class<?> type, String... names) {
        for (String name : names) {
            assertEquals(0, java.util.stream.Stream.of(type.getMethods())
                    .filter(method -> method.getName().equals(name))
                    .count(), type.getName() + " must not expose " + name);
        }
    }

    private Set<String> annotatedValues(String basePackage,
                                        Class<? extends java.lang.annotation.Annotation> componentAnnotation,
                                        Class<? extends java.lang.annotation.Annotation> valueAnnotation) {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(componentAnnotation));
        Set<String> values = new TreeSet<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
            Class<?> type = ClassUtils.resolveClassName(candidate.getBeanClassName(), getClass().getClassLoader());
            if (valueAnnotation == RequestMapping.class) {
                RequestMapping mapping = AnnotationUtils.findAnnotation(type, RequestMapping.class);
                if (mapping != null) {
                    values.addAll(nonEmpty(mapping.value()));
                    values.addAll(nonEmpty(mapping.path()));
                }
            } else if (valueAnnotation == TableName.class) {
                TableName tableName = AnnotationUtils.findAnnotation(type, TableName.class);
                if (tableName != null && !tableName.value().isEmpty()) {
                    values.add(tableName.value());
                }
            }
        }
        return values;
    }

    private Collection<String> nonEmpty(String[] values) {
        if (values == null || values.length == 0) {
            return Collections.emptyList();
        }
        return Arrays.asList(values);
    }

    private Set<String> expectedControllerBaseRoutes() {
        return sorted(
                "/admin/application",
                "/admin/application-cache",
                "/admin/application-scope-user",
                "/admin/application/application-client-flow-binding",
                "/admin/application/application-client-policy",
                "/admin/application/application-client-scope",
                "/admin/application/application-client-secret",
                "/admin/application/application-security-policy",
                "/admin/application/application-token-policy",
                "/admin/application/client",
                "/admin/application/client-auth-attempt",
                "/admin/application/endpoint",
                "/admin/application/mfa-trusted-device",
                "/admin/application/resource",
                "/admin/application/resource-catalog",
                "/admin/api/v1",
                "/admin/area",
                "/admin/data-protection",
                "/admin/datasource-config",
                "/admin/dict",
                "/admin/dict_category",
                "/admin/enterprise",
                "/admin/enterprise-ca",
                "/admin/enterprise-qualification",
                "/admin/enterprise-subject",
                "/admin/enterprise_auth",
                "/admin/file_chunk",
                "/admin/file_operate",
                "/admin/login-log",
                "/admin/menu",
                "/admin/observability/iam-observability-event",
                "/admin/operate-log",
                "/admin/organization",
                "/admin/organization-group",
                "/admin/parameter",
                "/admin/password-block",
                "/admin/personal",
                "/admin/platform/attachments",
                "/admin/platform/auth-flows",
                "/admin/platform/flow-event-outbox",
                "/admin/platform/flow-resolution-audit",
                "/admin/platform/oauth-scope",
                "/admin/platform/oauth2-grant-type",
                "/admin/platform/oss-publication-target",
                "/admin/platform/oss-purpose-binding",
                "/admin/platform/oss-storage-config",
                "/admin/platform/platform-flow-definition",
                "/admin/platform/platform-flow-execution",
                "/admin/platform/scope-claim-mapper",
                "/admin/platform/tenant-auth-page-asset",
                "/admin/platform/tenant-email-config",
                "/admin/platform/tenant-flow-definition",
                "/admin/platform/tenant-flow-execution",
                "/admin/platform/tenant-flow-selection",
                "/admin/platform/tenant-interaction-frontends",
                "/admin/platform/tenant-login-policy",
                "/admin/platform/tenant-sso-policy",
                "/admin/platform/passkey-rp-config",
                "/admin/platform/client-config-drift",
                "/admin/position",
                "/admin/protection/reveal-audit",
                "/admin/resource",
                "/admin/role",
                "/admin/role-group",
                "/admin/role_authority",
                "/admin/personal/avatar",
                "/admin/personal/password",
                "/admin/personal/contact",
                "/admin/personal/login-logs",
                "/admin/personal/social-bindings",
                "/admin/social-provider",
                "/admin/social-provider-config",
                "/admin/station",
                "/admin/station-group",
                "/admin/template",
                "/admin/template_field",
                "/admin/tenant",
                "/admin/tenant/auth-flows",
                "/admin/user",
                "/admin/user-group",
                "/admin/work-order",
                "/admin/work-order-template",
                "/admin/work-order-template-field",
                "/admin/workspace",
                "/{tenant}/auth/login",
                "/{tenant}/registration",
                "/openapi/sms",
                "/password-security",
                "/social-provider-secret-audit",
                "/user-role-relation");
    }

    private Set<String> expectedTables() {
        return sorted(
                "auto_segment_sequence",
                "sys_api_resource",
                "sys_application_protocol_profile",
                "sys_application_resource_binding",
                "sys_application",
                "sys_application_client",
                "sys_application_client_flow_binding",
                "sys_application_client_policy",
                "sys_application_client_scope",
                "sys_application_client_secret",
                "tenant_login_policy",
                "tenant_passkey_config",
                "sys_application_mfa",
                "sys_application_resource",
                "sys_application_scope_user",
                "sys_application_security_policy",
                "sys_application_token_policy",
                // Phase 4B moves the existing IAM-owned table into the scanned Administration scope.
                "sys_application_verification_policy",
                "sys_area",
                "sys_oss_upload_record",
                "sys_oss_upload_session",
                "sys_oss_storage_config",
                "sys_oss_purpose_binding",
                "sys_oss_sealed_credential",
                "sys_oss_storage_check_task",
                "sys_oss_config_publication",
                "sys_oss_publication_target",
                "sys_oss_publication_config",
                "sys_oss_publication_tenant",
                "sys_client_auth_attempt",
                "sys_datasource_config",
                "sys_dict",
                "sys_dict_category",
                "sys_enterprise",
                "sys_enterprise_auth",
                "sys_enterprise_ca",
                "sys_enterprise_qualification",
                "sys_enterprise_subject",
                "sys_iam_audit_outbox",
                "sys_iam_audit_record",
                "sys_platform_flow_event_outbox",
                "sys_platform_flow_resolution_audit",
                "sys_iam_event",
                "sys_iam_event_retention_lease",
                "sys_login_log",
                "sys_menu",
                "sys_menu_attribute",
                "sys_mfa_trusted_device",
                "sys_oauth_scope",
                "sys_operate_log",
                "sys_organization",
                "sys_organization_attribute",
                "sys_organization_group",
                "sys_parameter",
                "sys_password_block",
                "sys_password_security",
                "sys_platform_flow_definition",
                "sys_platform_flow_edge",
                "sys_platform_flow_execution",
                "sys_platform_flow_group",
                "sys_position",
                "sys_protected_field_bulk_task",
                "sys_protected_field_bulk_task_field",
                "sys_protected_field_mode_state",
                "sys_protected_field_reveal_audit",
                "sys_protected_field_value",
                // 公开账号安全（047）：同库操作记录与密码重置撤销待办，v2/0001–0004 双方言迁移。
                "sys_public_account_operation",
                "sys_public_password_reset_revocation",
                "sys_resource",
                "sys_role_attribute",
                "sys_role_authority",
                "sys_role_group",
                "sys_roles",
                "sys_scope_claim_mapper",
                "sys_sms_record",
                "sys_social_provider",
                "sys_social_provider_config",
                "sys_social_provider_secret_audit",
                "sys_social_user",
                "sys_station",
                "sys_station_attribute",
                "sys_station_group",
                "sys_template",
                "sys_template_field",
                "sys_user_attribute",
                "sys_user_consent",
                "sys_user_group",
                "sys_user_role_relation",
                "sys_users",
                "sys_work_order",
                "sys_work_order_execute_trace",
                "sys_work_order_template",
                "sys_work_order_template_field",
                "tenant_auth_page_profile",
                "tenant_auth_page_revision",
                "tenant_auth_page_asset",
                "tenant_email_config",
                "tenant_flow_definition",
                "tenant_flow_edge",
                "tenant_flow_execution",
                "tenant_flow_group",
                "tenant_flow_selection",
                "tenant_info",
                "tenant_interaction_frontend",
                "tenant_sso_policy");
    }

    private Set<String> sorted(String... values) {
        return new TreeSet<>(Arrays.asList(values));
    }
}
