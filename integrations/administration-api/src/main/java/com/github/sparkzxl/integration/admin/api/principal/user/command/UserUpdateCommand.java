package com.github.sparkzxl.integration.admin.api.principal.user.command;

import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBACAssignmentRef;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String userType;
    private String rbacModel;
    private String username;
    private String name;
    private String nickname;
    private String email;
    private String birthdate;
    private String gender;
    /**
     * 手机号。三态写入协议：
     * <ul>
     *   <li>原样回传掩码值（如 {@code 138****1234}）= 不变更，由保护写入计划保留原值；</li>
     *   <li>传新明文 = 变更，服务端校验格式后加密落库并刷新投影，验证标志自动置为未验证；</li>
     *   <li>传空并同时在 {@link #protectedClearFieldCodes} 声明 {@code PHONE} = 清空号码并删除投影。</li>
     * </ul>
     * 仅传空而未声明清空指令属于无操作（业务列为 NOT_NULL 更新策略）。
     */
    private String phoneNumber;
    private String address;
    private String avatar;
    private Integer positionStatus;
    private Boolean status;
    private String hmac;
    private RBACAssignmentRef rbacData;

    /**
     * 扩展属性；按键合并语义：只覆盖传入的键，未传键保持原值。
     */
    private Map<String, Object> customData;

    /**
     * 明确清空的受保护字段编码集合（如 {@code PHONE}、{@code EMAIL}）。
     *
     * <p>与对应命令字段传空配对使用才生效：清空语义 = 业务列置空 + 删除保护投影。
     * 未列出的字段不受本指令影响。</p>
     */
    private List<String> protectedClearFieldCodes;
}
