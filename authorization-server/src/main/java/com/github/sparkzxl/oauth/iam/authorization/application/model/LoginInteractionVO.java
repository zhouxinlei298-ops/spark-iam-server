package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SocialLoginProviderVO;

/**
 * 授权交互（主体认证 / 附加验证 / 授权确认）的聚合展示模型。
 *
 * <p>职责：把一次授权交互在当前步骤上需要的展示信息一次性收敛成一个只读模型，供前端登录页、
 * 附加验证页与授权确认页直接渲染。字段由应用层 {@code AuthorizationInteractionServiceImpl#getInteraction}
 * 组装，经 {@code GET /oauth/interaction/{interactionId}} 以 {@code no-store} 下发给 spark-user-web，
 * 前端按 {@link #expectedAction} 选择要渲染的页面。</p>
 *
 * <p>边界：本模型只承载"服务端已经裁决、且可以给浏览器看"的数据——公开挑战参数、脱敏投递目标
 * 与业务引导文案；任何 secret、验证码、proof、原始 assertion、Token 或未脱敏标识都不得进入本模型。
 * TOTP 绑定二维码这类含一次性 secret 的材料走独立的 {@code AuthorizationTotpEnrollmentVO} 接口，
 * 不在此处下发。</p>
 *
 * <p>字段按职责分为六组：应用与租户展示元数据、登录能力与自助开关、当前预期动作、
 * 附加验证展示（公开 / 脱敏）、Flow 执行组运行期状态、授权范围与交互会话。</p>
 *
 * <p>落位说明：本类按分包规范属于 {@code interfaces/response} 的 HTTP 响应 DTO；本子域沿用
 * "应用层直接消费 interfaces 请求/响应模型"的既定形态，因此 {@code AuthorizationInteractionService}
 * 直接返回本类型，而非另建协议无关读模型。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 * @see AuthorizationInteractionResultVO
 * @see LoginFlowGroupStateVO
 * @see ScopeVO
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "LoginInteractionVO", description = "统一登录交互展示信息")
public class LoginInteractionVO implements Serializable {

    private static final long serialVersionUID = -3054270818931955614L;

    // ===== 预期动作常量：与 expectedAction 字段取值一致，前端据此决定当前页面 =====

    /**
     * 期望前端执行主体认证。
     */
    public static final String ACTION_AUTHENTICATE = "AUTHENTICATE";
    /**
     * 期望前端执行附加验证。
     */
    public static final String ACTION_VERIFY = "VERIFY";
    /**
     * 期望前端确认授权。
     */
    public static final String ACTION_CONSENT = "CONSENT";

    // ===== 一、应用与租户展示元数据（来自可信应用登录策略快照，用于品牌展示与租户一致性校验） =====

    @ApiModelProperty("应用 ID")
    private String appId;

    /**
     * 租户别名（slug）。
     *
     * <p>只读字段：前端加载交互后用它校验当前 URL 的租户与交互所属租户是否一致，
     * 不一致时停止渲染。</p>
     */
    @ApiModelProperty("租户别名（用于前端租户一致性校验）")
    private String tenantSlug;

    @ApiModelProperty("应用名称")
    private String appName;

    @ApiModelProperty("应用图标")
    private String icon;

    @ApiModelProperty("应用类型")
    private String appType;

    // ===== 二、登录能力与自助开关（服务端已裁决，前端只按结果渲染入口） =====

    @ApiModelProperty("启用的登录方式")
    private String enabledLoginMethods;

    @ApiModelProperty("是否开放自助注册")
    private Boolean registrationEnabled;

    @ApiModelProperty("是否开放自助找回密码")
    private Boolean passwordResetEnabled;

    @ApiModelProperty("是否允许记住登录")
    private Boolean rememberMeEnabled;

    @ApiModelProperty("记住登录的有效期（秒），策略未启用时为 null")
    private Integer rememberMeMaxAgeSeconds;

    @ApiModelProperty("可用社交登录源")
    private List<SocialLoginProviderVO> socialProviders;

    @ApiModelProperty("服务端允许的主体认证方法（PASSWORD/PASSKEY/SOCIAL）")
    private List<String> authenticationMethods;

    // ===== 三、当前预期动作（AUTHENTICATE/VERIFY/CONSENT，前端渲染分支的唯一依据） =====

    @ApiModelProperty("当前预期动作：AUTHENTICATE/VERIFY/CONSENT")
    private String expectedAction;

    // ===== 四、附加验证展示：只下发服务端公开或已脱敏的内容，不含 proof / 验证码 / 原始 assertion =====

    @ApiModelProperty("当前交互是否等待附加验证")
    private Boolean verificationRequired;

    @ApiModelProperty("服务端选定的附加验证方法")
    private String verificationMethod;

    @ApiModelProperty("本例允许的附加验证方法集合")
    private List<String> verificationMethods;

    @ApiModelProperty("脱敏的附加验证投递目标")
    private String verificationMaskedTarget;

    @ApiModelProperty("当前附加验证方法是否支持重发")
    private Boolean verificationResendAvailable;

    @ApiModelProperty("附加验证重发剩余冷却时间（秒）")
    private Integer verificationResendAfterSeconds;

    /**
     * 本次附加验证是否要求先完成凭据绑定。
     *
     * <p>未绑定 TOTP 等凭据时，框架会把绑定做成同一次交互内的挑战：前端据此渲染二维码与
     * 动态码输入，而不是把用户引导到需要已登录会话的安全设置页面。</p>
     */
    @ApiModelProperty("本次附加验证是否要求先完成绑定")
    private Boolean verificationEnrollmentRequired;

    /**
     * 附加验证方法的公开挑战数据（仅公开参数，不含任何 secret）。
     *
     * <p>WebAuthn 第二因素通过 {@code webauthn} 键下发 challengeId 与
     * PublicKeyCredentialRequestOptions；浏览器据此调用 navigator.credentials.get。</p>
     */
    @ApiModelProperty("附加验证公开挑战数据")
    private Map<String, Object> verificationPublicAttributes;

    /**
     * 未绑定附加验证凭据时的引导（业务侧配置，来自应用附加验证策略）。
     *
     * <p>框架只下发"需要先绑定"的协议错误码；面向用户的文案与跳转目标属于业务职责，
     * 由宿主在此下发，供登录/验证页直接渲染。</p>
     */
    @ApiModelProperty("未绑定附加验证时的引导文案与跳转目标")
    private VerificationEnrollmentGuidanceVO verificationEnrollmentGuidance;

    // ===== 五、Flow 执行组运行期状态（跳过 / 备选耗尽等展示编码，前端只消费不判定） =====

    /**
     * 执行组运行期状态，由服务端按 {@code GroupPlanner} 结果产出。
     *
     * <p>展示编码包含 {@code SKIPPED_CONDITION}/{@code SKIPPED_ALTERNATIVE}/
     * {@code ALTERNATIVE_EXHAUSTED}；前端与模拟器只消费这些编码。</p>
     */
    @ApiModelProperty("执行组运行期状态")
    private List<LoginFlowGroupStateVO> flowGroups;

    // ===== 六、授权范围与交互会话（scope 供确认页展示；CSRF 与有效期供交互提交使用） =====

    @ApiModelProperty("本次授权请求的 scope（含展示元数据）")
    private List<ScopeVO> scopes;

    @ApiModelProperty("交互剩余有效时间（秒）")
    private Long expiresIn;

    @ApiModelProperty("本次服务端交互的 CSRF 令牌")
    private String csrfToken;

    /**
     * 未绑定附加验证凭据时的业务引导。
     *
     * <p>文案与跳转目标都由应用附加验证策略配置；未配置时前端使用内置默认文案与「安全设置」入口。</p>
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Data
    @Accessors(chain = true)
    @ApiModel(value = "VerificationEnrollmentGuidanceVO", description = "附加验证未绑定引导")
    public static class VerificationEnrollmentGuidanceVO implements Serializable {

        private static final long serialVersionUID = 1264296755223157639L;
        @ApiModelProperty("引导文案")
        private String message;

        @ApiModelProperty("引导跳转目标（相对路径或 HTTPS 地址）")
        private String url;
    }
}
