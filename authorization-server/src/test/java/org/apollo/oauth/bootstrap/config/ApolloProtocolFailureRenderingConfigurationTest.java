package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.exception.IamFailureClassifier;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.contract.IamErrorStatusPolicy;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorExposure;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.spring.web.failure.IamFailureEventPublisher;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.IamWebFailureContext;
import com.github.sparkzxl.iam.spring.web.failure.IamWebResponseContract;
import java.util.Locale;
import java.util.Map;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyAssertionException;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyChallengeException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * Apollo 协议错误渲染装配测试
 * </p>
 * <p>
 * 固定两件事：扩展目录在标准目录之上追加了 Passkey 断言错误码（标准码仍在），
 * 且协议取值域收敛后 error 是标准码、原业务码保留在 iam_error_code，公开文案仍可读。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
class ApolloProtocolFailureRenderingConfigurationTest {

    @Test
    @SuppressWarnings("unchecked")
    void catalogExtendsStandardDescriptorsAndConvergesPasskeyAssertionCode() {
        ProtocolErrorCatalog catalog = new ApolloProtocolFailureRenderingConfiguration().apolloProtocolErrorCatalog();

        // 标准目录仍在（否则其它协议错误会退化成 server_error）。
        assertThat(catalog.descriptor("invalid_interaction")).isNotNull();
        assertThat(catalog.descriptor("invalid_credentials")).isNotNull();
        // 框架标准目录不含 challenge_* 码，必须由宿主补齐。
        assertThat(catalog.descriptor(PasskeyChallengeException.CODE_NOT_FOUND)).isNotNull();
        // Passkey 断言错误码可被识别，且对客户端公开描述。
        for (String code : new String[]{PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                PasskeyAssertionException.CODE_ASSERTION_REJECTED}) {
            assertThat(catalog.descriptor(code)).isNotNull();
            assertThat(catalog.descriptor(code).exposure()).isEqualTo(ProtocolErrorExposure.PUBLIC);
            assertThat(catalog.descriptor(code).description()).isNotBlank();
            assertThat(IamErrorStatusPolicy.standard().status(catalog.descriptor(code))).isEqualTo(400);
        }

        IamResponsePolicies policies = new ApolloProtocolFailureRenderingConfiguration()
                .apolloIamResponsePolicies(catalog);
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                IamFailureClassifier.standard(), policies, IamFailureEventPublisher.noOp());

        IamResponse response = renderer.render(PasskeyAssertionException.credentialNotActive(null),
                new IamWebFailureContext("correlation-1", "interaction", "POST", "/oauth/interactions/resume",
                        IamWebResponseContract.INTERACTION));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.body()).isInstanceOf(Map.class);
        Map<?, ?> body = (Map<?, ?>) response.body();
        assertThat(body.get("error")).isEqualTo("invalid_request");
        assertThat(body.get("iam_error_code"))
                .isEqualTo(PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE);
        assertThat(String.valueOf(body.get("error_description")))
                .contains("该 Passkey 已在服务端撤销或停用");
    }

    @Test
    @SuppressWarnings("unchecked")
    void catalogDefaultsToChineseAndUsesEnglishWhenRequested() {
        ProtocolErrorCatalog catalog = new ApolloProtocolFailureRenderingConfiguration()
                .apolloProtocolErrorCatalog();

        assertThat(catalog.descriptor(OAuth2ErrorCodes.INVALID_CLIENT, null).description())
                .isEqualTo("客户端认证失败");
        assertThat(catalog.descriptor(OAuth2ErrorCodes.INVALID_CLIENT, Locale.SIMPLIFIED_CHINESE)
                .description()).isEqualTo("客户端认证失败");
        assertThat(catalog.descriptor(OAuth2ErrorCodes.INVALID_CLIENT,
                Locale.forLanguageTag("en-US")).description())
                .isEqualTo("Client authentication failed");
        assertThat(catalog.descriptor(PasskeyChallengeException.CODE_EXPIRED,
                Locale.forLanguageTag("en-US")).description())
                .isEqualTo("This Passkey sign-in request has expired. Please start sign-in again");

        IamResponsePolicies policies = new ApolloProtocolFailureRenderingConfiguration()
                .apolloIamResponsePolicies(catalog);
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                IamFailureClassifier.standard(), policies, IamFailureEventPublisher.noOp());
        IamWebFailureContext context = new IamWebFailureContext(
                "correlation-2", "token#issue", "POST", "/oauth/token",
                IamWebResponseContract.OAUTH2_PROTOCOL, null, Locale.forLanguageTag("en-US"));

        IamResponse response = renderer.render(AuthorizationServerException.publicError(
                OAuth2ErrorCodes.INVALID_CLIENT, null), context);

        Map<?, ?> body = (Map<?, ?>) response.body();
        assertThat(body.get("error")).isEqualTo(OAuth2ErrorCodes.INVALID_CLIENT);
        assertThat(body.get("error_description")).isEqualTo("Client authentication failed");
    }

    @Test
    @SuppressWarnings("unchecked")
    void disabledAccountUsesInvalidGrantEnvelopeAndStableInteractionCode() {
        ProtocolErrorCatalog catalog = new ApolloProtocolFailureRenderingConfiguration()
                .apolloProtocolErrorCatalog();
        IamResponsePolicies policies = new ApolloProtocolFailureRenderingConfiguration()
                .apolloIamResponsePolicies(catalog);
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                IamFailureClassifier.standard(), policies, IamFailureEventPublisher.noOp());

        IamResponse response = renderer.render(
                new IamException(OAuth2ErrorCodes.ACCOUNT_DISABLED, "account disabled"),
                new IamWebFailureContext("correlation-3", "interaction.resume", "POST",
                        "/oauth/interactions/resume", IamWebResponseContract.INTERACTION));

        assertThat(response.status()).isEqualTo(400);
        Map<?, ?> body = (Map<?, ?>) response.body();
        assertThat(body.get("error")).isEqualTo(OAuth2ErrorCodes.INVALID_GRANT);
        assertThat(body.get("iam_error_code")).isEqualTo(OAuth2ErrorCodes.ACCOUNT_DISABLED);
        assertThat(body.get("error_description")).isEqualTo("当前账号已停用，请联系管理员处理");
    }

    @Test
    @SuppressWarnings("unchecked")
    void lockedAccountUsesInvalidGrantEnvelopeAndTemporaryStateCode() {
        ProtocolErrorCatalog catalog = new ApolloProtocolFailureRenderingConfiguration()
                .apolloProtocolErrorCatalog();
        IamResponsePolicies policies = new ApolloProtocolFailureRenderingConfiguration()
                .apolloIamResponsePolicies(catalog);
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                IamFailureClassifier.standard(), policies, IamFailureEventPublisher.noOp());

        IamResponse response = renderer.render(
                new IamException(OAuth2ErrorCodes.ACCOUNT_LOCKED, "account temporarily locked"),
                new IamWebFailureContext("correlation-4", "interaction.resume", "POST",
                        "/oauth/interactions/resume", IamWebResponseContract.INTERACTION));

        assertThat(response.status()).isEqualTo(400);
        Map<?, ?> body = (Map<?, ?>) response.body();
        assertThat(body.get("error")).isEqualTo(OAuth2ErrorCodes.INVALID_GRANT);
        assertThat(body.get("iam_error_code")).isEqualTo(OAuth2ErrorCodes.ACCOUNT_LOCKED);
        assertThat(body.get("error_description")).isEqualTo("登录尝试次数过多，请稍后再试");
    }
}
