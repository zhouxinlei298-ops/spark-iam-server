package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * 公开账号 ALTCHA 人机挑战配置；密钥经部署配置下发，不落代码与日志，缺配置时适配器不可用。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-23 20:00:00
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.public-account.challenge.altcha")
public class PublicAccountChallengeProperties {

    /**
     * 显式启用 ALTCHA 挑战适配器；默认关闭时装配默认拒绝实现
     */
    private boolean enabled = false;

    /**
     * HMAC-SHA256 签名密钥（Base64 或口令字符串，至少 32 字节），来自部署配置，不进入日志
     */
    private String secret = "";

    /**
     * 求解空间上限，即浏览器最多尝试的计数边界；R5 实测校准默认 2e5（桌面最坏约 1.6s、期望约 0.8s），
     * 高威胁场景可调高到 1e6 加强档（桌面最坏约 8s），不宣称生产容量
     */
    private long maxnumber = 200000L;

    /**
     * 挑战有效期秒数；过期判定以服务端时钟为准
     */
    private long expiresInSeconds = 120L;

}
