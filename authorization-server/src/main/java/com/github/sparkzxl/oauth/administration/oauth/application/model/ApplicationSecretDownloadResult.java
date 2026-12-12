package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.io.Serializable;
import lombok.Getter;

/**
 * 应用当前有效客户端密钥下载结果：附件文件名与两行文本内容（appId、clientSecret）。
 *
 * <p>只承载附件字节，不携带 Servlet 类型；响应头的写出由接口层完成。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
@Getter
public class ApplicationSecretDownloadResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 附件文件名：client-secret-<应用标识>.txt */
    private final String fileName;

    /** 附件字节内容：appId 与 clientSecret 两行，UTF-8 */
    private final byte[] content;

    /**
     * ApplicationSecretDownloadResult构造器。
     *
     * @param fileName 附件文件名
     * @param content  附件字节内容
     */
    public ApplicationSecretDownloadResult(String fileName, byte[] content) {
        this.fileName = fileName;
        this.content = content;
    }
}
