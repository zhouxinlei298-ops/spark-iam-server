package com.github.sparkzxl.oauth.bff.infrastructure.api;

import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import java.io.InputStream;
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

    /**
     * 流式转发：请求体不经全量缓冲直传下游，供服务端接片等大请求使用。
     *
     * <p>响应体仍按字节缓冲返回（接片响应为小型 ETag JSON）。</p>
     *
     * @param method         HTTP方法
     * @param adminPath      管理Path（allowlist 已校验）
     * @param rawQuery       原始查询串
     * @param requestHeaders 请求请求头参数
     * @param body           请求体流；由调用方关闭
     * @param contentLength  请求体声明长度
     * @param session        会话参数
     * @return 下游响应
     */
    ResponseEntity<?> forwardStreaming(HttpMethod method,
                                       String adminPath,
                                       String rawQuery,
                                       HttpHeaders requestHeaders,
                                       InputStream body,
                                       long contentLength,
                                       BffSession session);
}
