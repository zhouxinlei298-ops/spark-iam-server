package org.apollo.oauth.sharedkernel.identity;

import cn.hutool.core.util.StrUtil;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.util.AddressUtil;
import com.github.sparkzxl.core.util.NetworkUtil;
import java.io.Serializable;
import javax.servlet.http.HttpServletRequest;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 登录态
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@Builder
public class LoginStatus implements Serializable {

    private static final long serialVersionUID = -3124612657759050173L;

    /***
     * 用户id
     */
    private Long id;
    /**
     * 账号
     */
    private String account;
    /**
     * 租户Id
     */
    private String tenantId;

    /**
     * 登录类型
     */
    private Type type;
    /**
     * 登录描述
     */
    private String description;

    /**
     * 登录浏览器
     */
    private String ua;
    /**
     * 登录IP
     */
    private String ip;
    /**
     * 登录地址
     */
    private String location;


    /**
     * 成功。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    public static LoginStatus success(Long id) {
        return LoginStatus.builder()
                .id(id)
                .tenantId(RequestLocalContextHolder.getTenantId())
                .type(Type.SUCCESS)
                .description("登录成功")
                .build().setInfo();
    }


    /**
     * 成功。
     *
     * @param id          主键ID
     * @param description 描述参数
     * @return 处理结果
     */
    public static LoginStatus success(Long id, String description) {
        return LoginStatus.builder()
                .id(id)
                .tenantId(RequestLocalContextHolder.getTenantId())
                .type(Type.SUCCESS)
                .description(description)
                .build().setInfo();
    }


    /**
     * 失败。
     *
     * @param account     账号参数
     * @param description 描述参数
     * @return 处理结果
     */
    public static LoginStatus fail(String account, String description) {
        return LoginStatus.builder()
                .tenantId(RequestLocalContextHolder.getTenantId())
                .type(Type.FAIL)
                .account(account)
                .description(description)
                .build().setInfo();
    }


    /**
     * 失败。
     *
     * @param id          主键ID
     * @param description 描述参数
     * @return 处理结果
     */
    public static LoginStatus fail(Long id, String description) {
        return LoginStatus.builder()
                .id(id)
                .tenantId(RequestLocalContextHolder.getTenantId())
                .type(Type.FAIL)
                .description(description)
                .build().setInfo();
    }

    /**
     * pwd错误。
     *
     * @param id          主键ID
     * @param description 描述参数
     * @return 处理结果
     */
    public static LoginStatus pwdError(Long id, String description) {
        return LoginStatus.builder()
                .id(id)
                .tenantId(RequestLocalContextHolder.getTenantId())
                .type(Type.PWD_ERROR)
                .description(description)
                .build();
    }

    private LoginStatus setInfo() {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes == null) {
            return this;
        }
        HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
        if (request == null) {
            return this;
        }
        String tempUa = StrUtil.sub(request.getHeader("user-agent"), 0, 500);
        String ipAddress = NetworkUtil.getIpAddress(request);
        String tempLocation = AddressUtil.getRegion(ipAddress);
        this.ua = tempUa;
        this.ip = ipAddress;
        this.location = tempLocation;
        return this;
    }

    /**
     * 类型。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Getter
    public enum Type {
        /**
         * 登录态
         */
        SUCCESS,
        PWD_ERROR,
        FAIL
    }

}
