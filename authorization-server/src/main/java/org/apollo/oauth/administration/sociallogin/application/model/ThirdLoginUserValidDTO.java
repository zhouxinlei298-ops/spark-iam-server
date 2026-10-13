package org.apollo.oauth.administration.sociallogin.application.model;

import java.io.Serializable;
import lombok.Data;

/**
 * 第三方登录用户Valid数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Data
public class ThirdLoginUserValidDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String platUserId;
    private String accountId;
    private String userPhone;
    private String platform;
}
