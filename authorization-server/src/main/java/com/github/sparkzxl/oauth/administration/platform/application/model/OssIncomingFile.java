package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.io.IOException;
import java.io.InputStream;
import lombok.Value;

/**
 * 传输无关的上传字节源，每次打开由调用方关闭。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
public class OssIncomingFile {

    /**
     * 原始文件名，只用于格式校验与显示。
     */
    String fileName;

    /**
     * 上传声明的完整字节数，服务端回读后必须一致。
     */
    long size;

    /**
     * 每次打开新的字节流，调用方负责关闭。
     */
    Source source;

    /**
     * 打开上传字节流，由存储适配器负责关闭。
     *
     * @return 由调用方关闭的字节流
     */
    public InputStream open() throws IOException {
        return source.open();
    }

    /**
     * 按需打开原始上传内容的输入流来源，文件内容不进入命令对象。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    @FunctionalInterface
    public interface Source {

        /**
         * 打开本次上传的输入流，由调用方在处理结束后关闭。
         *
         * @return 本次上传内容的输入流
         */
        InputStream open() throws IOException;
    }
}
