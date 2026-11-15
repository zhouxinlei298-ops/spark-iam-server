package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.warrenstrange.googleauth.ICredentialRepository;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpEnrollmentQrGenerator;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp.TotpProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloTOTP登记QrGenerator。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloTotpEnrollmentQrGenerator implements TotpEnrollmentQrGenerator {

    private static final String ISSUER = "AuthCloud";

    /**
     * {@inheritDoc}
     */
    @Override
    public TotpEnrollmentQrMaterial generate(String accountName) {
        CapturingCredentialRepository repository = new CapturingCredentialRepository();
        String otpAuthUri = TotpProvider.withDefaultConfig(repository).getTotpUrl(accountName, ISSUER);
        if (StringUtils.isBlank(repository.secret)) {
            throw new IllegalStateException("Unable to create TOTP enrollment material");
        }
        return new TotpEnrollmentQrMaterial(repository.secret, otpAuthUri);
    }

    /**
     * Capturing凭证仓储。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class CapturingCredentialRepository implements ICredentialRepository {
        private String secret;

        /**
         * {@inheritDoc}
         */
        @Override
        public String getSecretKey(String userId) {
            return null;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void saveUserCredentials(String userId, String secretKey, int validationCode,
                                        java.util.List<Integer> scratchCodes) {
            secret = secretKey;
        }
    }
}
