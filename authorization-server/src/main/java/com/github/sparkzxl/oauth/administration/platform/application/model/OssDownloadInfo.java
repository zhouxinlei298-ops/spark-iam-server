package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Value;

/**
 * 已鉴权文件的可信展示信息与已验证大小。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssDownloadInfo {

    /**
     * 可信的原始文件名。
     */
    String fileName;

    /**
     * 回读验证并持久化的文件字节数。
     */
    long size;

    /**
     * 真实内容检测的媒体类型。
     */
    String mediaType;
}
