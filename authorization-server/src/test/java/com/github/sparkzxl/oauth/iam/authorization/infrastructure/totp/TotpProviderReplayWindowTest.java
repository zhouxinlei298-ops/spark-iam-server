package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;

import com.warrenstrange.googleauth.ICredentialRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * TOTP 防重放窗口必须覆盖校验器的完整接受窗口。
 */
class TotpProviderReplayWindowTest {

    @Test
    void replayWindowCoversDefaultThreeStepSkew() {
        TotpProvider provider = TotpProvider.withDefaultConfig(mock(ICredentialRepository.class));

        // (2 * 3 + 1) * 30s = 210s
        assertThat(provider.replayWindowMillis()).isEqualTo(210_000L);
    }

    @Test
    void replayWindowFollowsConfiguredStepAndSkew() {
        TotpProvider provider = new TotpProvider(mock(ICredentialRepository.class),
                new TotpConfig().setPeriod(60_000L).setWindowSize(1));

        // (2 * 1 + 1) * 60s = 180s
        assertThat(provider.replayWindowMillis()).isEqualTo(180_000L);
    }
}
