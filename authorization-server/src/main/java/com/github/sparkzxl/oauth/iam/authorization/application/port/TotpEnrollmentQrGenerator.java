package com.github.sparkzxl.oauth.iam.authorization.application.port;

import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;

/**
 * <p>
 * TOTP 绑定材料生成端口。
 * </p>
 * <p>
 * 只向应用层返回服务端专属的 secret 与 otpauth URI；二维码渲染由前端使用 URI 完成，
 * 服务端不生成图片，也不把 secret 写入任何响应 DTO。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface TotpEnrollmentQrGenerator {

    /**
     * 生成绑定材料。
     *
     * @param accountName 账户名
     * @return TOTP 绑定材料
     */
    TotpEnrollmentQrMaterial generate(String accountName);
}
