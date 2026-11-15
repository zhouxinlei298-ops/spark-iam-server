package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;

import java.io.File;
import lombok.Getter;

/**
 * TOTP配置。
 *
 * @author yadong.zhang (yadong.zhang0415(a)gmail.com)
 * @version 1.0.0
 * @since 1.0.0
 */
@Getter
public class TotpConfig {
    /**
     * 生成验证码的位数。
     */
    private int digits = 6;
    /**
     * 时间步长（毫秒），按 RFC 6238 定义，默认 30 秒。
     *
     * @see <a href="https://tools.ietf.org/html/rfc6238#section-5.2" target="_blank">5.2.  Validation and Time-Step Size</a>
     */
    private long period = 30000;
    /**
     * 允许的时间步偏差（±windowSize 步），默认 3，与 GoogleAuth 默认值一致。
     */
    private int windowSize = 3;
    /**
     * 加密算法（HMACSHA1、HMACSHA256、HMACSHA512）。
     */
    private TotpAlgorithm algorithm = TotpAlgorithm.HmacSHA1;

    private String qrcodeTempPath = System.getProperties().getProperty("user.home") + File.separator + "jap" + File.separator + "temp";

    private int qrcodeWidth = 200;

    private int qrcodeHeight = 200;

    private String qrcodeImgType = "gif";

    /**
     * 设置Digits。
     *
     * @param digits digits参数
     * @return 处理结果
     */
    public TotpConfig setDigits(int digits) {
        this.digits = digits;
        return this;
    }

    /**
     * 设置Period。
     *
     * @param period period参数
     * @return 处理结果
     */
    public TotpConfig setPeriod(long period) {
        this.period = period;
        return this;
    }

    /**
     * 设置WindowSize。
     *
     * @param windowSize windowSize参数
     * @return 处理结果
     */
    public TotpConfig setWindowSize(int windowSize) {
        this.windowSize = windowSize;
        return this;
    }

    /**
     * 设置Algorithm。
     *
     * @param algorithm algorithm参数
     * @return 处理结果
     */
    public TotpConfig setAlgorithm(TotpAlgorithm algorithm) {
        this.algorithm = algorithm;
        return this;
    }

    /**
     * 设置二维码TempPath。
     *
     * @param qrcodeTempPath 二维码TempPath参数
     * @return 处理结果
     */
    public TotpConfig setQrcodeTempPath(String qrcodeTempPath) {
        this.qrcodeTempPath = qrcodeTempPath;
        return this;
    }

    /**
     * 设置二维码Width。
     *
     * @param qrcodeWidth 二维码Width参数
     * @return 处理结果
     */
    public TotpConfig setQrcodeWidth(int qrcodeWidth) {
        this.qrcodeWidth = qrcodeWidth;
        return this;
    }

    /**
     * 设置二维码Height。
     *
     * @param qrcodeHeight 二维码Height参数
     * @return 处理结果
     */
    public TotpConfig setQrcodeHeight(int qrcodeHeight) {
        this.qrcodeHeight = qrcodeHeight;
        return this;
    }

    /**
     * 设置二维码Img类型。
     *
     * @param qrcodeImgType 二维码Img类型参数
     * @return 处理结果
     */
    public TotpConfig setQrcodeImgType(String qrcodeImgType) {
        this.qrcodeImgType = qrcodeImgType;
        return this;
    }
}
