package com.github.sparkzxl.oauth.administration.principal.interfaces;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.application.model.JustAuthSourceOptionVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.JustAuthSourceAllowlist;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.Mockito.mock;

/**
 * 社交提供方Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
class SocialProviderControllerTest {

    @Test
    void listsServerRegisteredJustAuthSources() {
        SocialProviderController controller = new SocialProviderController(
                mock(SocialProviderService.class), new JustAuthSourceAllowlist(Collections.emptyList()));

        assertThat(controller.listJustAuthSources())
                .extracting(JustAuthSourceOptionVO::getValue, JustAuthSourceOptionVO::getLabel)
                .contains(tuple("GITEE", "码云（GITEE）"),
                        tuple("WECHAT_ENTERPRISE", "企业微信二维码登录（WECHAT_ENTERPRISE）"));
    }
}
