package org.apollo.integration.admin.http.internal;

/**
 * Central registry of the HTTP resource paths consumed by the administration proxies.
 *
 * <p>The paths live under the versioned {@code /admin/api/v1} sub-tree so they are
 * distinct from the legacy BFF-facing controllers (which use ad-hoc DTOs under
 * {@code /admin/{resource}}). The legacy controllers speak their own request/response
 * model and are out of scope for the multi-protocol contract; these paths are the
 * /**
 * 管理Paths。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public final class AdministrationPaths {

    /**
     * 根
     */
    public static final String ROOT = "/admin/api/v1";

    private AdministrationPaths() {
    }

    // 身份
    public static final String USERS_PAGE = ROOT + "/users:page";
    public static final String USERS_LIST = ROOT + "/users:list";
    public static final String USERS_BY_ID = ROOT + "/users/{id}";
    public static final String USERS_BY_CODE = ROOT + "/users:by-code";
    public static final String USERS_BY_USERNAME = ROOT + "/users:by-username";
    public static final String USERS_BY_PHONE = ROOT + "/users:by-phone";
    public static final String USERS_BY_PHONE_AND_ORG = ROOT + "/users:by-phone-and-organization";
    public static final String USERS_SAVE = ROOT + "/users";
    public static final String USERS_UPDATE = ROOT + "/users/{id}";
    public static final String USERS_CHANGE_PASSWORD = ROOT + "/users/{id}:change-password";
    public static final String USERS_FORGOT_PASSWORD = ROOT + "/users:forgot-password";
    public static final String USERS_CUSTOM_DATA = ROOT + "/users/{id}:custom-data";
    public static final String USERS_DELETE = ROOT + "/users/{id}";
    public static final String USERS_DELETE_PHYSICAL = ROOT + "/users/{id}:physical";
    public static final String USERS_REGISTER = ROOT + "/users:register";

    public static final String USER_ROLES_ENTERPRIRE_RESET = ROOT + "/user-roles:reset-enterprise";

    // 组织
    public static final String ORGANIZATIONS_PAGE = ROOT + "/organizations:page";
    public static final String ORGANIZATIONS_LIST = ROOT + "/organizations:list";
    public static final String ORGANIZATIONS_LIST_RECURSIVE = ROOT + "/organizations:list-recursive";
    public static final String ORGANIZATIONS_COUNT = ROOT + "/organizations:count";
    public static final String ORGANIZATIONS_BY_ID = ROOT + "/organizations/{id}";
    public static final String ORGANIZATIONS_BY_PARAM = ROOT + "/organizations:by-param";
    public static final String ORGANIZATIONS_PARENT_IDS = ROOT + "/organizations/{id}:parent-ids";
    public static final String ORGANIZATIONS_SAVE = ROOT + "/organizations";
    public static final String ORGANIZATIONS_UPDATE = ROOT + "/organizations/{id}";
    public static final String ORGANIZATIONS_DELETE = ROOT + "/organizations/{id}";
    public static final String ORGANIZATIONS_USERS = ROOT + "/organizations:users";

    public static final String ORG_GROUPS_PAGE = ROOT + "/organization-groups:page";
    public static final String ORG_GROUPS_LIST = ROOT + "/organization-groups:list";
    public static final String ORG_GROUPS_BY_ID = ROOT + "/organization-groups/{id}";
    public static final String ORG_GROUPS_SAVE = ROOT + "/organization-groups";
    public static final String ORG_GROUPS_UPDATE = ROOT + "/organization-groups/{id}";
    public static final String ORG_GROUPS_DELETE = ROOT + "/organization-groups/{id}";

    public static final String ORG_SCOPES_PAGE = ROOT + "/organization-scopes:page";
    public static final String ORG_SCOPES_LIST = ROOT + "/organization-scopes:list";
    public static final String ORG_SCOPES_SAVE = ROOT + "/organization-scopes";
    public static final String ORG_SCOPES_DELETE = ROOT + "/organization-scopes/{id}";

    public static final String STATIONS_PAGE = ROOT + "/stations:page";
    public static final String STATIONS_LIST = ROOT + "/stations:list";
    public static final String STATIONS_BY_ID = ROOT + "/stations/{id}";
    public static final String STATIONS_SAVE = ROOT + "/stations";
    public static final String STATIONS_UPDATE = ROOT + "/stations/{id}";
    public static final String STATIONS_DELETE = ROOT + "/stations/{id}";
    public static final String STATIONS_USERS = ROOT + "/stations:users";

    // 企业
    public static final String ENTERPRISES_PAGE = ROOT + "/enterprises:page";
    public static final String ENTERPRISES_LIST = ROOT + "/enterprises:list";
    public static final String ENTERPRISES_BY_ID = ROOT + "/enterprises/{id}";
    public static final String ENTERPRISES_BY_CODE = ROOT + "/enterprises:by-code";
    public static final String ENTERPRISES_SAVE = ROOT + "/enterprises";
    public static final String ENTERPRISES_UPDATE = ROOT + "/enterprises/{id}";
    public static final String ENTERPRISES_REGISTER = ROOT + "/enterprises:register";
    public static final String ENTERPRISES_USERS = ROOT + "/enterprises:users";
    public static final String ENTERPRISES_REGISTER_USER = ROOT + "/enterprises:register-user";
    public static final String ENTERPRISES_QUALIFICATION_BATCH = ROOT + "/enterprises:save-with-qualifications";

    public static final String ENTERPRISE_AUTHS_PAGE = ROOT + "/enterprise-auths:page";
    public static final String ENTERPRISE_AUTHS_BY_ID = ROOT + "/enterprise-auths/{id}";
    public static final String ENTERPRISE_AUTHS_BY_SOCIAL = ROOT + "/enterprise-auths:by-social-code";
    public static final String ENTERPRISE_AUTHS_LIST_BY_SOCIAL = ROOT + "/enterprise-auths:list-by-social-code";
    public static final String ENTERPRISE_AUTHS_BY_USER = ROOT + "/enterprise-auths:by-user";
    public static final String ENTERPRISE_AUTHS_LIST_BY_USER = ROOT + "/enterprise-auths:list-by-user";
    public static final String ENTERPRISE_AUTHS_SAVE = ROOT + "/enterprise-auths";
    public static final String ENTERPRISE_AUTHS_UPDATE = ROOT + "/enterprise-auths/{id}";

    public static final String ENTERPRISE_CAS_PAGE = ROOT + "/enterprise-cas:page";
    public static final String ENTERPRISE_CAS_LIST_BY_SOCIAL = ROOT + "/enterprise-cas:list-by-social-code";
    public static final String ENTERPRISE_CAS_BY_PARAM = ROOT + "/enterprise-cas:by-param";
    public static final String ENTERPRISE_CAS_SAVE = ROOT + "/enterprise-cas";
    public static final String ENTERPRISE_CAS_DELETE = ROOT + "/enterprise-cas/{id}";

    public static final String ENTERPRISE_QUALS_PAGE = ROOT + "/enterprise-qualifications:page";
    public static final String ENTERPRISE_QUALS_LIST = ROOT + "/enterprise-qualifications:list";
    public static final String ENTERPRISE_QUALS_BY_ID = ROOT + "/enterprise-qualifications/{id}";
    public static final String ENTERPRISE_QUALS_SAVE = ROOT + "/enterprise-qualifications";
    public static final String ENTERPRISE_QUALS_UPDATE = ROOT + "/enterprise-qualifications/{id}";
    public static final String ENTERPRISE_QUALS_DELETE = ROOT + "/enterprise-qualifications/{id}";

    public static final String ENTERPRISE_SUBJECTS_BY_ID = ROOT + "/enterprise-subjects/{id}";
    public static final String ENTERPRISE_SUBJECTS_BY_CODE = ROOT + "/enterprise-subjects:by-code";
    public static final String ENTERPRISE_SUBJECTS_SAVE = ROOT + "/enterprise-subjects";
    public static final String ENTERPRISE_SUBJECTS_UPDATE = ROOT + "/enterprise-subjects/{id}";

    // 访问权限
    public static final String ROLES_PAGE = ROOT + "/roles:page";
    public static final String ROLES_LIST = ROOT + "/roles:list";
    public static final String ROLES_BY_ID = ROOT + "/roles/{id}";
    public static final String ROLES_SAVE = ROOT + "/roles";
    public static final String ROLES_UPDATE = ROOT + "/roles/{id}";
    public static final String ROLES_DELETE = ROOT + "/roles/{id}";

    public static final String ROLE_AUTHORITY_LIST = ROOT + "/role-authorities:by-role";
    public static final String ROLE_AUTHORITY_BATCH_SAVE = ROOT + "/role-authorities:batch-save";

    public static final String MENUS_ROUTERS = ROOT + "/menus:routers";
    public static final String MENUS_TREE = ROOT + "/menus:tree";

    // 平台
    public static final String DICTIONARIES_LIST = ROOT + "/dictionaries:list";
    public static final String AREAS_LIST = ROOT + "/areas:list";
    public static final String AREAS_TREE = ROOT + "/areas:tree";

    // 认证
    public static final String TOKENS_RESTRICT_LOGIN = ROOT + "/tokens:restrict-login";
    public static final String TOKENS_MFA_CONFIG = ROOT + "/tokens:mfa-config";
    public static final String TOKENS_USERINFO = ROOT + "/tokens:userinfo";
    public static final String TOKENS_REVOKE = ROOT + "/tokens:revoke";
    public static final String TOKENS_MFA_CHALLENGE = ROOT + "/tokens:mfa-challenge";

    // 第三方登录应用
    public static final String THIRD_LOGIN_APPLICATIONS_SAVE = ROOT + "/third-login-applications:save";

    // 联邦
    public static final String THIRD_LOGIN_USERS_PAGE = ROOT + "/third-login-users:page";
    public static final String THIRD_LOGIN_USER_ACCOUNTS_PAGE = ROOT + "/third-login-user-accounts:page";
    public static final String THIRD_LOGIN_USERS_LIST = ROOT + "/third-login-users:list";
    public static final String THIRD_LOGIN_USERS_BY_PARAM = ROOT + "/third-login-users:by-param";
    public static final String THIRD_LOGIN_USERS_BY_ID = ROOT + "/third-login-users/{id}";
    public static final String THIRD_LOGIN_USERS_VALID_APP = ROOT + "/third-login-users:valid-app";
    public static final String THIRD_LOGIN_USERS_SAVE = ROOT + "/third-login-users";
    public static final String THIRD_LOGIN_USERS_UPDATE = ROOT + "/third-login-users/{id}";
    public static final String THIRD_LOGIN_USERS_DELETE = ROOT + "/third-login-users/{id}";

    /**
     * 展开。
     *
     * @param path  path参数
     * @param name  名称参数
     * @param value 值参数
     * @return 字符串结果
     */
    public static String expand(String path, String name, String value) {
        return path.replace("{" + name + "}", encode(value));
    }

    /**
     * 展开。
     *
     * @param path  path参数
     * @param name  名称参数
     * @param value 值参数
     * @return 字符串结果
     */
    public static String expand(String path, String name, long value) {
        return path.replace("{" + name + "}", Long.toString(value));
    }

    private static String encode(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("%", "%25")
                .replace("/", "%2F")
                .replace(" ", "%20")
                .replace("#", "%23");
    }
}
