/*
 * Copyright (c) 2020-2040, 北京符节科技有限公司 (support@fujieid.com & https://www.fujieid.com).
 * <p>
 * Licensed under the GNU LESSER GENERAL PUBLIC LICENSE 3.0;
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.gnu.org/licenses/lgpl.html
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;

import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.io.FileUtil;
import com.warrenstrange.googleauth.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TOTP提供者。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-07 09:08:53
 */
public class TotpProvider {

    private static final Logger logger = LoggerFactory.getLogger(TotpProvider.class);

    @Getter
    private final GoogleAuthenticator authenticator;
    private final TotpConfig mfaConfig;

    /**
     * with默认配置。
     *
     * @param credentialRepository 凭证Repository参数
     * @return 处理结果
     */
    public static TotpProvider withDefaultConfig(ICredentialRepository credentialRepository) {
        return new TotpProvider(credentialRepository, new TotpConfig());
    }

    /**
     * TotpProvider构造器。
     *
     * @param credentialRepository 凭证Repository参数
     * @param mfaConfig            MFA配置参数
     */
    public TotpProvider(ICredentialRepository credentialRepository, TotpConfig mfaConfig) {
        this.mfaConfig = mfaConfig;
        this.authenticator = new GoogleAuthenticator(new GoogleAuthenticatorConfig.GoogleAuthenticatorConfigBuilder()
                .setCodeDigits(mfaConfig.getDigits())
                .setTimeStepSizeInMillis(mfaConfig.getPeriod())
                .setWindowSize(mfaConfig.getWindowSize())
                .setHmacHashFunction(HmacHashFunction.valueOf(mfaConfig.getAlgorithm().name()))
                .build());
        authenticator.setCredentialRepository(credentialRepository);
    }

    /**
     * 返回动态码的完整接受窗口毫秒数。
     *
     * <p>校验器允许 ±windowSize 个时间步，防重放键必须覆盖整个窗口，否则窗口尾部仍可重放。</p>
     *
     * @return 接受窗口毫秒
     */
    public long replayWindowMillis() {
        return (2L * mfaConfig.getWindowSize() + 1L) * mfaConfig.getPeriod();
    }

    /**
     * 获取密钥键。
     *
     * @param username 用户名参数
     * @return 字符串结果
     */
    public String getSecretKey(String username) {
        return authenticator.getCredentialRepository().getSecretKey(username);
    }

    /**
     * 获取tpURL。
     *
     * @param username 用户名参数
     * @param issuer   issuer参数
     * @return 字符串结果
     */
    public String getTotpUrl(String username, String issuer) {
        final GoogleAuthenticatorKey key = authenticator.createCredentials(username);
        return GoogleAuthenticatorQRGenerator.getOtpAuthTotpURL(issuer, username, key);
    }

    /**
     * 获取OtpQr编码URL。
     *
     * @param username 用户名参数
     * @param issuer   issuer参数
     * @return 字符串结果
     */
    public String getOtpQrCodeUrl(String username, String issuer) {
        final GoogleAuthenticatorKey key = authenticator.createCredentials(username);
        return GoogleAuthenticatorQRGenerator.getOtpAuthURL(issuer, username, key);
    }

    /**
     * 验证用户名。
     *
     * @param username 用户名参数
     * @param otpCode  otp编码参数
     * @return 是否成功
     */
    public boolean verifyByUsername(String username, int otpCode) {
        return authenticator.authorizeUser(username, otpCode);
    }

    /**
     * 验证密钥。
     *
     * @param secret  密钥参数
     * @param otpCode otp编码参数
     * @return 是否成功
     */
    public boolean verifyBySecret(String secret, int otpCode) {
        return authenticator.authorize(secret, otpCode);
    }

    /**
     * 获取Otp二维码文件。
     *
     * @param username 用户名参数
     * @param issuer   issuer参数
     * @return 处理结果
     */
    public File getOtpQrcodeFile(String username, String issuer) {
        String tempFilePath = mfaConfig.getQrcodeTempPath();
        String tempFileFullPath = tempFilePath.concat(username)
                .concat(String.valueOf(System.currentTimeMillis()))
                .concat(".")
                .concat(mfaConfig.getQrcodeImgType());
        logger.debug("Create QR code: {}", tempFileFullPath);
        File file = FileUtil.newFile(tempFileFullPath);
        if (FileUtil.exist(file)) {
            FileUtil.del(file);
        } else {
            FileUtil.mkParentDirs(file);
        }
        return QrCodeUtil.generate(getTotpUrl(username, issuer),
                mfaConfig.getQrcodeWidth(), mfaConfig.getQrcodeHeight(), file);
    }

    /**
     * 获取Otp二维码文件基础64。
     *
     * @param username   用户名参数
     * @param issuer     issuer参数
     * @param deleteFile 删除文件参数
     * @return 字符串结果
     */
    public String getOtpQrcodeFileBase64(String username, String issuer, boolean deleteFile) {
        File imgFile = this.getOtpQrcodeFile(username, issuer);
        Image image = ImgUtil.read(imgFile);
        String base64Str = ImgUtil.toBase64DataUri(image, mfaConfig.getQrcodeImgType());
        if (deleteFile) {
            FileUtil.del(imgFile);
        }
        return base64Str;
    }
}
