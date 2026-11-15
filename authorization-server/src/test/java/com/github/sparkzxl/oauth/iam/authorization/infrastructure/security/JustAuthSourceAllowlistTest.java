package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import java.util.Arrays;
import java.util.Collections;
import me.zhyd.oauth.config.AuthSource;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.JustAuthSourceAllowlist;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Just认证来源允许清单测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class JustAuthSourceAllowlistTest {

    @Test
    void allowsBuiltInJustAuthSources() {
        JustAuthSourceAllowlist allowlist = new JustAuthSourceAllowlist(Collections.emptyList());
        assertTrue(allowlist.isAllowed("GITEE"));
        assertTrue(allowlist.isAllowed("GITHUB"));
        assertTrue(allowlist.isAllowed("WECHAT_ENTERPRISE"));
        assertTrue(allowlist.isAllowed("DINGTALK_V2"));
    }

    @Test
    void allowsCustomSourceBeansByName() {
        AuthSource custom = customSource("dingtalk_new");
        JustAuthSourceAllowlist allowlist = new JustAuthSourceAllowlist(Collections.singletonList(custom));
        assertTrue(allowlist.isAllowed("dingtalk_new"));
    }

    @Test
    void rejectsImplementationClassNamesAndPackages() {
        JustAuthSourceAllowlist allowlist = new JustAuthSourceAllowlist(Collections.emptyList());
        assertFalse(allowlist.isAllowed("com.example.EvilAdapter"));
        assertFalse(allowlist.isAllowed("https://evil.example/oauth/authorize"));
        assertFalse(allowlist.isAllowed("java.lang.Runtime"));
        assertFalse(allowlist.isAllowed(null));
        assertFalse(allowlist.isAllowed(""));
    }

    @Test
    void skipsUnreadableCustomSourceBeans() {
        AuthSource broken = new AuthSource() {
            @Override
            public String authorize() {
                return "https://x";
            }

            @Override
            public String accessToken() {
                return "https://x";
            }

            @Override
            public String userInfo() {
                return "https://x";
            }

            @Override
            public String getName() {
                throw new IllegalStateException("bean not ready");
            }

            @Override
            public String refresh() {
                return null;
            }

            @Override
            public Class<? extends me.zhyd.oauth.request.AuthDefaultRequest> getTargetClass() {
                return null;
            }
        };
        JustAuthSourceAllowlist allowlist = new JustAuthSourceAllowlist(Arrays.asList(customSource("ok"), broken));
        assertTrue(allowlist.isAllowed("ok"));
        assertFalse(allowlist.isAllowed("broken"));
    }

    private AuthSource customSource(String name) {
        return new AuthSource() {
            @Override
            public String authorize() {
                return "https://x";
            }

            @Override
            public String accessToken() {
                return "https://x";
            }

            @Override
            public String userInfo() {
                return "https://x";
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public String refresh() {
                return null;
            }

            @Override
            public Class<? extends me.zhyd.oauth.request.AuthDefaultRequest> getTargetClass() {
                return null;
            }
        };
    }
}
