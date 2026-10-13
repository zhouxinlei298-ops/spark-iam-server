package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录用户Valid查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginUserValidQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private String platUserId;
    private String accountId;
    private String userPhone;
    private String platform;
}
