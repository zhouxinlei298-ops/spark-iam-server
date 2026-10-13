package org.apollo.oauth.administration.api.authentication;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Restrict登录结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RestrictLoginResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean allowLogin;
}
