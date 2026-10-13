package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录用户绑定。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginUserBinding implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String callbackId;
    private Long userId;
}
