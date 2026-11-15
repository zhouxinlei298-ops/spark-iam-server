package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;

/**
 * 客户端上传声明，目标和供应商ID不得由调用方指定。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssUploadRequest {

    /**
     * 原文件名，续传时必须与原会话一致。
     */
    String fileName;

    /**
     * 声明的完整文件字节数。
     */
    long size;

    /**
     * 单个完整分片的字节数。
     */
    long partSize;

    /**
     * 声明的分片总数。
     */
    int partCount;

    /**
     * 当前主体范围内的摘要查询提示，不代表全局文件身份。
     */
    String hint;

    /**
     * 续传时必须携带的服务端会话标识。
     */
    String sessionId;
}
