package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import com.github.sparkzxl.iam.oauth2.client.OAuth2ClientAuthenticationMethod;
import com.github.sparkzxl.iam.oauth2.client.OAuth2Utils;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.util.Collections;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestOperations;

/**
 * Rest模板BFF令牌Revocation。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class RestTemplateBffTokenRevocation implements BffTokenRevocation {

    private final RestOperations restOperations;
    private final OidcClientRegistrationRepository registrationRepository;
    private final String registrationId;

    /**
     * RestTemplateBffTokenRevocation构造器。
     *
     * @param restOperations         restOperations参数
     * @param registrationRepository 注册Repository参数
     * @param registrationId         注册ID
     */
    public RestTemplateBffTokenRevocation(RestOperations restOperations,
                                          OidcClientRegistrationRepository registrationRepository,
                                          String registrationId) {
        this.restOperations = restOperations;
        this.registrationRepository = registrationRepository;
        this.registrationId = registrationId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revoke(String token, String tokenTypeHint, String clientId) {
        if (StringUtils.isBlank(token)) {
            return;
        }
        OAuth2ClientRegistration registration = registration();
        if (StringUtils.isNotBlank(clientId) && !StringUtils.equals(clientId, registration.clientId())) {
            throw new IllegalArgumentException("BFF session client does not match its configured registration");
        }
        if (registration.revocationEndpoint() == null) {
            throw new IllegalStateException("BFF OAuth2 revocation endpoint is not configured");
        }
        restOperations.postForEntity(registration.revocationEndpoint(), request(token, tokenTypeHint, registration),
                Void.class);
    }

    private OAuth2ClientRegistration registration() {
        if (StringUtils.isBlank(registrationId)) {
            throw new IllegalStateException("BFF registration ID is not configured");
        }
        OidcClientRegistration registration = registrationRepository.findByRegistrationId(registrationId)
                .orElseThrow(() -> new IllegalStateException("BFF OIDC registration is not configured"));
        return registration.oauth2();
    }

    private HttpEntity<MultiValueMap<String, String>> request(String token, String tokenTypeHint,
                                                              OAuth2ClientRegistration registration) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add(OAuth2ParameterNames.TOKEN, token);
        if (StringUtils.isNotBlank(tokenTypeHint)) {
            form.add(OAuth2ParameterNames.TOKEN_TYPE_HINT, tokenTypeHint);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        String authenticationMethod = OAuth2Utils.clientAuthenticationMethod(registration);
        if (OAuth2ClientAuthenticationMethod.CLIENT_SECRET_BASIC.equals(authenticationMethod)) {
            headers.set(HttpHeaders.AUTHORIZATION,
                    OAuth2Utils.basicAuthorization(registration.clientId(), registration.clientSecret()));
        } else if (OAuth2ClientAuthenticationMethod.CLIENT_SECRET_POST.equals(authenticationMethod)) {
            form.add(OAuth2ParameterNames.CLIENT_ID, registration.clientId());
            form.add(OAuth2ParameterNames.CLIENT_SECRET, registration.clientSecret());
        } else {
            throw new IllegalStateException("BFF token revocation requires a confidential OAuth2 client");
        }
        return new HttpEntity<>(form, headers);
    }
}
