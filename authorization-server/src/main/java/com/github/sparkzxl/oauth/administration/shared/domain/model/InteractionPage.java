package com.github.sparkzxl.oauth.administration.shared.domain.model;

import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionType;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * 交互页契约 v1 支持的页面。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public enum InteractionPage {

    /**
     * 登录页。
     */
    LOGIN("login"),

    /**
     * 注册页。
     */
    REGISTER("register"),

    /**
     * 找回密码页。
     */
    FORGOT_PASSWORD("forgot-password"),

    /**
     * Consent 页。
     */
    CONSENT("consent"),

    /**
     * 附加验证页。
     */
    VERIFICATION("verification"),

    /**
     * 退出确认页。
     */
    LOGOUT_CONFIRM("logout-confirm");

    private final String routeName;

    /**
     * 前端登记契约**明确不承接**、由框架保留内置交互响应的交互类型。
     *
     * <p>这些类型没有页面落点：账号选择由框架返回协议响应，自动批准不产生外部页面。
     * 与之相对，任何「应当承接但没有映射」的类型都属于配置漂移，解析器必须落到受控异常页，
     * 不允许静默回退成框架原样响应。{@code InteractionPageTest} 用穷尽性测试锁住这个划分。</p>
     */
    private static final Set<AuthorizationInteractionType> FRAMEWORK_OWNED_TYPES =
            EnumSet.of(AuthorizationInteractionType.ACCOUNT_SELECTION_REQUIRED,
                    AuthorizationInteractionType.AUTO_APPROVE);

    InteractionPage(String routeName) {
        this.routeName = routeName;
    }

    /**
     * URL 路由段。
     *
     * @return 页面路由名
     */
    public String routeName() {
        return routeName;
    }

    /**
     * 按外部页面名解析。
     *
     * @param value 页面名
     * @return 页面；未知时返回空
     */
    public static java.util.Optional<InteractionPage> fromRouteName(String value) {
        for (InteractionPage page : values()) {
            if (page.routeName.equals(value)) {
                return java.util.Optional.of(page);
            }
        }
        return java.util.Optional.empty();
    }

    /**
     * 按授权交互类型解析支持的前端页面。
     *
     * @param type 授权交互类型
     * @return 页面；前端登记契约不承接的交互类型返回空
     */
    public static Optional<InteractionPage> fromAuthorizationInteractionType(AuthorizationInteractionType type) {
        if (type == null) {
            return Optional.empty();
        }
        switch (type) {
            case LOGIN_REQUIRED:
                return Optional.of(LOGIN);
            case CONSENT_REQUIRED:
                return Optional.of(CONSENT);
            case VERIFICATION_REQUIRED:
                return Optional.of(VERIFICATION);
            case LOGOUT_CONFIRMATION_REQUIRED:
                return Optional.of(LOGOUT_CONFIRM);
            default:
                return Optional.empty();
        }
    }

    /**
     * 判断交互类型是否由框架自身承载。
     *
     * @param type 授权交互类型
     * @return 前端登记契约明确不承接、由框架保留内置交互响应时返回 true
     */
    public static boolean isFrameworkOwned(AuthorizationInteractionType type) {
        return type != null && FRAMEWORK_OWNED_TYPES.contains(type);
    }
}
