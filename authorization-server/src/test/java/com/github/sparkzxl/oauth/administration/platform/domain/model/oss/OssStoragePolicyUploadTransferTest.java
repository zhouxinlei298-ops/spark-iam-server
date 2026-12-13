package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 上传传输方式判定纯函数测试：显式覆盖与内网特征启发式。
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
class OssStoragePolicyUploadTransferTest {

    /**
     * 显式 relay/direct 覆盖 auto 启发式。
     */
    @Test
    void explicitTransferOverridesHeuristic() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "relay", "https://cdn.example.com")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "direct", "http://10.0.0.5:9000")).isEqualTo(OssUploadTransferEnum.DIRECT);
    }

    /**
     * RFC1918、loopback、link-local 与 IPv6 回环判定为中转。
     */
    @Test
    void privateAddressesResolveToRelay() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://10.11.21.222:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://192.168.1.10:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://172.16.0.9:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://172.31.255.1:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://127.0.0.1:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://169.254.2.3:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[::1]:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://localhost:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
    }

    /**
     * 内网域名后缀判定为中转；含相似片段的公网域名不受启发式误伤。
     */
    @Test
    void internalSuffixesResolveToRelay() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://minio.default.svc.cluster.local:9000"))
                .isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "https://minio.internal")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://node.local:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        // 相似片段不是后缀：公网域名仍判定为直传。
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "https://minio.internal.example")).isEqualTo(OssUploadTransferEnum.DIRECT);
    }

    /**
     * 公网域名与公网 IP 判定为直传；172.8 属公网段。
     */
    @Test
    void publicAddressesResolveToDirect() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "https://oss.example.com")).isEqualTo(OssUploadTransferEnum.DIRECT);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://172.8.0.9:9000")).isEqualTo(OssUploadTransferEnum.DIRECT);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "https://tzhy-gccg.zjnjzx.com")).isEqualTo(OssUploadTransferEnum.DIRECT);
    }

    /**
     * 空白传输方式按 auto 归一；无法解析的地址按中转失败关闭。
     */
    @Test
    void blankTransferAndUnparsableEndpointFailClosed() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                null, "https://oss.example.com")).isEqualTo(OssUploadTransferEnum.DIRECT);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                " ", "https://oss.example.com")).isEqualTo(OssUploadTransferEnum.DIRECT);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "::::not-a-uri")).isEqualTo(OssUploadTransferEnum.RELAY);
    }

    /**
     * IPv6 唯一本地（fc00::/7）与链路本地（fe80::/10）判定为中转，公网 IPv6 走直传。
     */
    @Test
    void privateIpv6AddressesResolveToRelay() {
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[fd00::10]:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[fc12:3456::1]:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[fe80::1]:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[fe9a::2]:9000")).isEqualTo(OssUploadTransferEnum.RELAY);
        assertThat(OssStoragePolicy.resolveUploadTransfer(
                "auto", "http://[2001:db8::1]:9000")).isEqualTo(OssUploadTransferEnum.DIRECT);
    }

    /**
     * 未知编码拒绝。
     */
    @Test
    void unknownCodeIsRejected() {
        assertThatThrownBy(() -> OssStoragePolicy.resolveUploadTransfer(
                "proxy", "https://oss.example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
