package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import java.util.List;
import java.util.stream.Stream;
import com.github.sparkzxl.oauth.administration.oauth.application.model.GrantTypeOptionVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * 验证授权类型元数据只暴露当前运行时支持的选项。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
class Oauth2GrantTypeControllerTest {

    /**
     * 隐式授权已从产品运行时移除，管理端配置目录必须同步收敛，避免继续创建新配置。
     */
    @Test
    @SuppressWarnings("unchecked")
    void optionsExcludeNoLongerSupportedImplicitGrant() {
        ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows =
                (ObjectProvider<ExtensionAuthorizationGrantHandler>) mock(ObjectProvider.class);
        doReturn(Stream.empty()).when(extensionGrantFlows).orderedStream();

        List<GrantTypeOptionVO> options = new Oauth2GrantTypeController(extensionGrantFlows).options();

        assertThat(options)
                .extracting(GrantTypeOptionVO::getType)
                .containsExactly("authorization_code", "client_credentials", "refresh_token")
                .doesNotContain("implicit");
    }
}
