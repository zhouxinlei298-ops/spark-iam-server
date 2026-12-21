package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.core.entity.UploadFileModel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 中继传输策略的地址形态：接片地址是后端相对路径，访问地址按部署 origin 拼绝对 URL；
 * 未配置 origin 时保持相对路径。直连模式的供应商直链不经过本类逻辑。
 *
 * @author zhouxinlei
 * @since 2026-12-14
 */
class RelayOssTransferGatewayTest {

    /**
     * 配置了浏览器 origin：访问地址为绝对 URL，且指向访问语义端点。
     */
    @Test
    void accessUrlIsAbsoluteWhenBrowserOriginConfigured() {
        UploadFileModel model = new UploadFileModel();
        model.setFileId(55L);
        RelayOssTransferGateway gateway = new RelayOssTransferGateway("http://localhost:3000");
        gateway.accessUrl(new OssAccessTransferContext(model, null, "bucket", "iam/verified/x.png"));

        assertThat(model.getFileUrl())
                .startsWith("http://localhost:3000/api/bff/admin/platform/attachments/access?id=55&expires=")
                .contains("&sig=");
        assertThat(model.getFileUrlExpiresAt()).isNotNull();
    }

    /**
     * 未配置 origin：输出相对路径（无部署上下文场景）。
     */
    @Test
    void accessUrlStaysRelativeWithoutOrigin() {
        UploadFileModel model = new UploadFileModel();
        model.setFileId(56L);
        RelayOssTransferGateway gateway = new RelayOssTransferGateway(null);
        gateway.accessUrl(new OssAccessTransferContext(model, null, "bucket", "iam/verified/x.png"));

        assertThat(model.getFileUrl())
                .startsWith("/api/bff/admin/platform/attachments/access?id=56&expires=");
    }

}
