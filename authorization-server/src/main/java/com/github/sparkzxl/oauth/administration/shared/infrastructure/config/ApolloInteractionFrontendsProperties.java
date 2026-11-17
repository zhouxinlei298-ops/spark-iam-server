package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 部署级交互页前端登记配置。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark.iam.interaction-frontends")
public class ApolloInteractionFrontendsProperties {

    /**
     * 未绑定租户或绑定项不可用时使用的默认前端 app-id；必须指向 ACTIVE 登记项，
     * 且其 origin 通常应等于 {@code spark.iam.deployment.browser-origin}。
     */
    private String defaultAppId;

    /**
     * 部署级交互前端登记表。每个 app-id 只能有一个有效登记项，
     * 未登记、状态不可用或契约校验失败的前端不会被解析器选中。
     */
    private List<Frontend> frontends = new ArrayList<>();

    /**
     * 设置前端登记项。
     *
     * @param frontends 登记项
     */
    public void setFrontends(List<Frontend> frontends) {
        this.frontends = frontends == null ? Collections.emptyList() : new ArrayList<>(frontends);
    }

    /**
     * 前端登记配置项。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    @Getter
    @Setter
    public static class Frontend {

        /** 前端部署标识，必须与租户绑定记录中的 app-id 精确匹配。 */
        private String appId;

        /** 浏览器访问该前端的 origin；必须通过部署可信域校验。 */
        private URI origin;
        /**
         * 页面路径模板；{@code {tenant}} 可选，出现时替换为租户 slug。
         * 不含占位符时不追加租户路径；根路径 {@code /} 表示直接从 origin 拼接页面路径。
         */
        private String basePath = "/tenant/{tenant}";

        /** 前端交互页契约版本；当前实现只接受 {@code v1}。 */
        private String contractVersion = "v1";

        /** 页面类型到前端路径的映射；缺少目标页面时解析 fail-closed。 */
        private List<Page> pages = new ArrayList<>();

        /**
         * 受控异常页路径（origin 下的绝对路径，支持 {@code /#/...} 形式的 hash 路由），
         * 用于落点解析失败、交互失效等需要友好提示的场景。
         *
         * <p>异常页路径不再写死：每个登记前端声明自己的异常页；**留空即沿用
         * {@link InteractionFrontendRegistry} 的 {@code DEFAULT_ERROR_PATH}**（现为 {@code /auth/error}），
         * 避免默认值在配置类与注册表两处各写一份。承载异常页的前端必须自行实现该页面。</p>
         */
        private String errorPath;

        /** 登记状态；{@code ACTIVE} 可被解析，{@code DRAIN} 仅用于排空并回退默认前端。 */
        private String status = "ACTIVE";
    }

    /**
     * 页面类型与前端路由映射。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    @Getter
    @Setter
    public static class Page {

        /** 页面类型，必须对应 {@code InteractionPage} 支持的类型。 */
        private String type;

        /** 页面路径，必须是安全的绝对应用路径（支持 {@code /#/...} hash 路由）并拼接在 {@code basePath} 之后。 */
        private String path;
    }
}
