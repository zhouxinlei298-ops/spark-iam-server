package com.github.sparkzxl.oauth.bff.infrastructure.api;

import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/**
 * BFF管理Api客户端。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public interface BffAdminApiClient {

    /**
     * 转发。
     *
     * @param method         method参数
     * @param adminPath      管理Path参数
     * @param rawQuery       raw查询条件
     * @param requestHeaders 请求请求头参数
     * @param body           body参数
     * @param session        会话参数
     * @return 处理结果
     */
    ResponseEntity<?> forward(HttpMethod method,
                              String adminPath,
                              String rawQuery,
                              HttpHeaders requestHeaders,
                              byte[] body,
                              BffSession session);
}
