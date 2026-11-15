package com.github.sparkzxl.oauth.iam.authorization.application.model;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 交互失效只读恢复提示的导航结果。
 * </p>
 *
 * <p>出口恒为顶层导航（303）：{@code recovered=true} 表示出口 A（原 Client 已登记回调 + 一次性
 * {@code recovery_token}），{@code false} 表示出口 B（宿主受控异常页）。模型只承载目标地址与出口标记，
 * 不包含恢复记录内容、身份或令牌材料。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
@Getter
@Setter
@Accessors(chain = true)
public class InteractionRecoveryRedirectVO {

    /**
     * 顶层导航目标地址。
     */
    private String location;

    /**
     * 是否进入受控自动恢复（出口 A）。
     */
    private boolean recovered;
}
