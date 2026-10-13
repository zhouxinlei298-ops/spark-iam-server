package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.apollo.oauth.administration.api.identity.UserSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationSaveCommand;

/**
 * 第三方登录应用命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginApplicationCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private String callbackId;
    private String tenantId;
    private String platformId;
    private String appId;
    private UserRegistration user;
    private ThirdLoginUserSaveCommand thirdLoginUser;
    private OrganizationBinding organization;
    private EnterpriseSaveCommand enterprise;

    /**
     * 用户注册。
     *
     * @author zhouxinlei
     * @since 2026-10-03
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserRegistration implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;
        private String userCode;
        private UserSaveCommand profile;
        /**
         * 更新资料
         */
        private Boolean updateProfile;
        /**
         * 密码Encoded
         */
        private Boolean passwordEncoded;
    }

    /**
     * 组织绑定。
     *
     * @author zhouxinlei
     * @since 2026-10-03
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrganizationBinding implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long organizationId;
        private OrganizationSaveCommand organization;
        private Long roleId;
    }
}
