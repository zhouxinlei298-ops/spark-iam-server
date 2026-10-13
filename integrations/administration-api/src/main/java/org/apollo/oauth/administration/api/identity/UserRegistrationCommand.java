package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户注册命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRegistrationCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private UserSaveCommand user;
    private String organizationName;
    private String organizationCode;
    /**
     * 组织
     */
    private org.apollo.oauth.administration.api.organization.OrganizationSaveCommand organization;
}
