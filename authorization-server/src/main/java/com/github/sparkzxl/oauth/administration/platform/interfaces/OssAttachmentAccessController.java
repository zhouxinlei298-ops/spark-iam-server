package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.core.base.result.R;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.access.OssAttachmentAccessTicketSigner;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.util.function.BiConsumer;

/**
 * 通过附件ID获取短期地址或鉴权下载，不接受调用方提供的OSS位置。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/platform/attachments")
@Api(tags = "附件访问")
public class OssAttachmentAccessController {

    private final FileOperateService fileOperateService;

    /**
     * 每次访问重新鉴权并生成短期地址，响应禁止缓存。
     *
     * @param id       附件ID
     * @param response HTTP响应
     * @return 短期访问地址及到期时间
     */
    @GetMapping("/access-url")
    @ApiOperation("获取附件短期访问地址")
    public R<OssAttachmentAccessVO> accessUrl(@RequestParam Long id, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return R.success(fileOperateService.accessUrl(id));
    }

    /**
     * 按当前租户及主体校验归属后访问原始附件。
     *
     * <p>同一端点承接两种语义：默认 {@code attachment}（显式下载）；{@code disposition=inline}
     * 为内联访问（图片/PDF 预览，支持 Range），供 {@code access-url} 返回的访问地址使用。
     * 两者共用同一鉴权与流式转发链路，且**都要求登录态与附件归属**：票据（expires+sig）
     * 只提供短期时效与防篡改，用于管理端同源渲染；不用于匿名分享或外链分发。</p>
     *
     * @param id          附件ID
     * @param disposition 处置语义：attachment（默认）或 inline
     * @param request     HTTP请求
     * @param response    文件流响应
     */
    @GetMapping("/download")
    @ApiOperation("按附件ID访问（inline 预览或 attachment 下载）")
    public void download(@RequestParam Long id,
                         @RequestParam(value = "disposition", required = false, defaultValue = "attachment")
                         String disposition,
                         @RequestParam(value = "expires", required = false) Long expires,
                         @RequestParam(value = "sig", required = false) String sig,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        // 携带票据的请求校验签名与时效（过期/篡改 403）；不带票据走登录态与归属鉴权（显式下载/历史兼容）。
        if (expires != null || sig != null) {
            boolean valid = expires != null && OssAttachmentAccessTicketSigner.verify(id, expires, sig);
            if (!valid) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "附件访问地址无效或已过期");
            }
        }
        boolean inline = "inline".equalsIgnoreCase(disposition.trim());
        BiConsumer<OssDownloadInfo, InputStream> receiver =
                (info, input) -> {
                    if (inline) {
                        OssDownloadResponses.writeInline(info, input, request, response);
                    } else {
                        OssDownloadResponses.write(info, input, request, response);
                    }
                };
        fileOperateService.download(id, receiver);
    }
}
