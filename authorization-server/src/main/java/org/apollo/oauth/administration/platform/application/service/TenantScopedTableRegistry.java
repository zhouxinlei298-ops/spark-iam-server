package org.apollo.oauth.administration.platform.application.service;

import java.util.*;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 租户ScopedTable注册表。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Component
public class TenantScopedTableRegistry {

    private static final Pattern TABLE_NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    private static final List<String> TENANT_DATA_TABLES = Collections.unmodifiableList(Arrays.asList(
            "sys_platform_flow_event_outbox",
            "sys_platform_flow_resolution_audit",
            "sys_iam_event",
            "sys_iam_audit_record",
            "sys_login_log",
            "sys_operate_log",
            "sys_oss_upload_record",
            "sys_oss_upload_session",
            "sys_oss_publication_tenant",
            "sys_datasource_config",
            "sys_work_order_execute_trace",
            "sys_work_order",
            "sys_client_auth_attempt",
            "sys_mfa_trusted_device",
            "sys_application_resource_binding",
            "sys_application_protocol_profile",
            "sys_api_resource",
            "sys_application_client_flow_binding",
            "sys_application_security_policy",
            "sys_application_client_policy",
            "sys_application_client_scope",
            "sys_application_client_secret",
            "sys_application_verification_policy",
            "sys_application_mfa",
            "sys_application_resource",
            "sys_application_scope_user",
            "sys_application_token_policy",
            "sys_application_client",
            "sys_application",
            "sys_application_scope",
            "sys_application_scope_data",
            "tenant_flow_edge",
            "tenant_flow_execution",
            "tenant_flow_group",
            "tenant_flow_definition",
            "tenant_flow_selection",
            "sys_social_provider_secret_audit",
            "sys_social_user",
            "sys_social_provider_config",
            "sys_user_consent",
            "sys_user_role_relation",
            "sys_user_attribute",
            "sys_user_group",
            "sys_password_block",
            "sys_password_security",
            "sys_passkey_credential",
            "sys_webauthn_challenge",
            "sys_verification_challenge",
            "sys_user_verification_credential",
            "sys_recovery_code",
            "sys_users",
            "sys_public_account_operation",
            "sys_public_password_reset_revocation",
            "sys_enterprise_auth",
            "sys_enterprise_ca",
            "sys_enterprise_qualification",
            "sys_enterprise_subject",
            "sys_enterprise",
            "sys_organization_attribute",
            "sys_organization_group",
            "sys_organization_region",
            "sys_position",
            "sys_organization",
            "sys_menu_attribute",
            "sys_menu",
            "sys_parameter",
            "sys_resource",
            "sys_role_attribute",
            "sys_role_authority",
            "sys_role_group",
            "sys_roles",
            "sys_station_attribute",
            "sys_station",
            "sys_station_group",
            "sys_template_field",
            "sys_template",
            "sys_protected_field_reveal_audit",
            "sys_protected_field_value",
            "tenant_email_config",
            "tenant_sso_policy",
            "tenant_login_policy",
            "tenant_passkey_config",
            "tenant_interaction_frontend",
            "tenant_auth_page_profile",
            "tenant_auth_page_revision",
            "tenant_auth_page_asset"));

    private static final String TENANT_INFO_TABLE = "tenant_info";

    static {
        Set<String> uniqueTables = new HashSet<>();
        for (String table : tenantScopedTables()) {
            if (!TABLE_NAME.matcher(table).matches() || !uniqueTables.add(table)) {
                throw new IllegalStateException("Invalid or duplicate tenant-scoped table: " + table);
            }
        }
    }

    /**
     * 获取租户数据Tables。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<String> getTenantDataTables() {
        return TENANT_DATA_TABLES;
    }

    /**
     * 获取租户信息Table。
     *
     * @return 字符串结果
     */
    public String getTenantInfoTable() {
        return TENANT_INFO_TABLE;
    }

    /**
     * 获取租户ScopedTables。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<String> getTenantScopedTables() {
        List<String> tables = new ArrayList<>(TENANT_DATA_TABLES);
        tables.add(TENANT_INFO_TABLE);
        return Collections.unmodifiableList(tables);
    }

    private static List<String> tenantScopedTables() {
        List<String> tables = new ArrayList<>(TENANT_DATA_TABLES);
        tables.add(TENANT_INFO_TABLE);
        return tables;
    }
}
