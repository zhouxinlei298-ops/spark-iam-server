package org.apollo.oauth.administration.api.authentication;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 应用MFA配置结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationMfaConfigResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String mfaType;
    private boolean mfaStatus;
    private String mfaSmsNumber;
}
