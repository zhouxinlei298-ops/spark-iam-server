package org.apollo.oauth.administration.api.identity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 用户结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResult implements Serializable {

    private static final long serialVersionUID = 1420376921897447245L;
    private Long id;
    private String userCode;
    private String userType;
    private String userTypeName;
    private String rbacModel;
    private String rbacModelName;
    private String username;
    private String name;
    private String nickname;
    private String email;
    /**
     * 邮箱掩码值；仅用于普通安全读取。
     */
    private String emailMasked;
    private Boolean emailVerified;
    private String birthdate;
    private String gender;
    private String phoneNumber;
    /**
     * 手机号掩码值；仅用于普通安全读取。
     */
    private String phoneNumberMasked;
    private Boolean phoneNumberVerified;
    private String address;
    private String avatar;
    private Integer positionStatus;
    private String positionStatusName;
    private Boolean status;
    private String statusName;
    private RBACResult rbacData;
    private Long organizationCount;
    private LocalDateTime createdAt;
    private Map<String, Object> customData;
}
