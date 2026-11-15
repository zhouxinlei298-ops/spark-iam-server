package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Arrays;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 密码证明请求，密码仅在当前请求中存活。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@JsonIgnoreProperties
public final class PasswordAuthenticationProofDTO extends AuthenticationProofDTO {

    @Getter
    private String username;
    private char[] password;

    /**
     * 密码。
     *
     * @return 处理结果
     */
    public char[] password() {
        return password;
    }

    /**
     * 清理。
     *
     */
    public void clear() {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }
}
