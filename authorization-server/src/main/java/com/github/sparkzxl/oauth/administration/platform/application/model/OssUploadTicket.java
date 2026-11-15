package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;

/**
 * 仅返回业务会话与短期上传地址，不包含供应商会话标识。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public final class OssUploadTicket {

    /**
     * 服务端会话标识，不暴露供应商上传ID。
     */
    private final String sessionId;

    /**
     * 本次允许使用的短期上传地址，不可修改。
     */
    private final List<String> urls;

    /**
     * 保存上传会话及供应商临时上传地址。
     *
     * @param sessionId 服务端上传会话标识
     * @param urls      供应商短期上传地址列表
     */
    public OssUploadTicket(String sessionId, List<String> urls) {
        this.sessionId = sessionId;
        this.urls = Collections.unmodifiableList(new ArrayList<>(urls));
    }
}
