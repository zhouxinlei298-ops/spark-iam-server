package com.github.sparkzxl.integration.admin.api.platform.protection.result;

import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealErrorCode;

import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

/**
 * 定向单用户明文数据揭示响应：与用户契约同词表的完整资料，保护字段直接给明文。
 *
 * <p>不向调用方暴露数据保护技术元数据，也没有逐字段结果列表：调用方只判断
 * {@code errorCode}（null 即成功）后直接读字段。请求级拒绝或任一字段解密失败时
 * 全量失败关闭，只返回错误码，不返回轮廓与任何明文。email、phoneNumber 为揭示
 * 明文；邮箱、手机号掩码与密文不出现在本响应。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@Data
@Builder
public class UserPlaintextDataResult implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 请求级结果码；null 表示成功，字段可直接消费。
     */
    private ProtectedFieldRevealErrorCode errorCode;
    private Long userId;
    private String userCode;
    private String userType;
    private String username;
    private String name;
    private String nickname;
    /**
     * 邮箱明文；来自受控揭示。
     */
    private String email;
    private Boolean emailVerified;
    /**
     * 手机号明文；来自受控揭示。
     */
    private String phoneNumber;
    private Boolean phoneNumberVerified;
    private String birthdate;
    private String gender;
    private String address;
    private String avatar;
    private Integer positionStatus;
    private Boolean status;

    /**
     * 返回不包含明文的结果摘要。
     *
     * @return 脱敏后的结果摘要
     */
    @Override
    public String toString() {
        return "UserPlaintextDataResult{errorCode=" + errorCode + ", userId=" + userId + ", userCode='" + userCode
                + "', username='" + username + "', name='" + name + "', nickname='" + nickname + "', email=***"
                + ", phoneNumber=***" + ", status=" + status + "}";
    }
}
