package com.github.sparkzxl.oauth.administration.principal.application.model;

import lombok.Getter;

/**
 * <p>
 * 公开账号人机挑战签发结果；payload 为供应商挑战 JSON 字符串，由浏览器本地求解后原样回传。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-23 20:00:00
 */
@Getter
public class PublicAccountChallengeVO {

    /**
     * 供应商挑战 JSON，浏览器只负责求解，不得修改任何字段
     */
    private final String payload;

    /**
     * 挑战剩余有效期秒数，超期后服务端按过期拒绝
     */
    private final long expiresIn;

    /**
     * 创建挑战签发结果
     *
     * @param payload    供应商挑战 JSON，非空
     * @param expiresIn 剩余有效期秒数，正数
     */
    public PublicAccountChallengeVO(String payload, long expiresIn) {
        this.payload = payload;
        this.expiresIn = expiresIn;
    }
}
