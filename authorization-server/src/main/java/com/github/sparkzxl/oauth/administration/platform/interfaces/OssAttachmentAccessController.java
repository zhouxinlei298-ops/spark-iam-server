package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.core.base.result.R;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.OssAttachmentAccessTicketSigner;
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
 * 通过附件ID获取短期访问地址、内联访问或鉴权下载，不接受调用方提供的OSS位置。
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
     * 部署契约（提供浏览器可达的前端 origin，用于访问地址绝对化）。
     */
    private final com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract deploymentContract;

    /**
     * 每次访问重新鉴权并生成短期访问地址（绝对地址，浏览器可直接使用），响应禁止缓存。
     *
     * @param id       附件ID
     * @param request  HTTP请求（用于把相对地址拼成浏览器可直连的绝对地址）
     * @param response HTTP响应
     * @return 短期访问地址及到期时间
     */
    @GetMapping("/access-url")
    @ApiOperation("获取附件短期访问地址")
    public R<OssAttachmentAccessVO> accessUrl(@RequestParam Long id,
                                             HttpServletRequest request,
                                             HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        OssAttachmentAccessVO access = fileOperateService.accessUrl(id);
        access.setUrl(OssAccessUrlSupport.absolute(
                request, deploymentContract.browserOrigin(), access.getUrl()));
        return R.success(access);
    }

    /**
     * 访问附件内容（内联预览语义）：图片/PDF 直接渲染，支持 Range。
     *
     * <p>这是「访问地址」的内容端点，{@code access-url} 与上传合并返回的 fileUrl 都指向它；
     * 下载请使用 {@code /download}。票据（expires+sig）只提供短期时效与防篡改，仍要求
     * 登录态与附件归属，不用于匿名分享。</p>
     *
     * @param id       附件ID
     * @param expires  票据过期时间戳（可选）
     * @param sig      票据签名（可选）
     * @param request  HTTP请求
     * @param response 文件流响应
     */
    @GetMapping("/access")
    @ApiOperation("按附件ID访问内容（内联预览，支持 Range）")
    public void access(@RequestParam Long id,
                       @RequestParam(value = "expires", required = false) Long expires,
                       @RequestParam(value = "sig", required = false) String sig,
                       HttpServletRequest request,
                       HttpServletResponse response) {
        verifyTicket(id, expires, sig);
        stream(id, true, request, response);
    }

    /**
     * 下载附件（附件语义，浏览器触发保存）。
     *
     * <p>默认 attachment；保留 {@code disposition=inline} 以兼容历史内联地址。
     * 与 {@code /access} 共用同一鉴权与流式转发链路。</p>
     *
     * @param id          附件ID
     * @param disposition 处置语义：attachment（默认）或 inline（历史兼容）
     * @param expires     票据过期时间戳（可选）
     * @param sig         票据签名（可选）
     * @param request     HTTP请求
     * @param response    文件流响应
     */
    @GetMapping("/download")
    @ApiOperation("按附件ID下载")
    public void download(@RequestParam Long id,
                         @RequestParam(value = "disposition", required = false, defaultValue = "attachment")
                         String disposition,
                         @RequestParam(value = "expires", required = false) Long expires,
                         @RequestParam(value = "sig", required = false) String sig,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        verifyTicket(id, expires, sig);
        stream(id, "inline".equalsIgnoreCase(disposition.trim()), request, response);
    }

    /**
     * 携带票据时校验签名与时效（过期/篡改 403）；不带票据走登录态与归属鉴权。
     *
     * @param id      附件ID
     * @param expires 票据过期时间戳
     * @param sig     票据签名
     */
    private static void verifyTicket(Long id, Long expires, String sig) {
        if (expires == null && sig == null) {
            return;
        }
        boolean valid = expires != null && OssAttachmentAccessTicketSigner.verify(id, expires, sig);
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "附件访问地址无效或已过期");
        }
    }

    /**
     * 统一鉴权与流式转发：内联预览或附件下载。
     *
     * @param id       附件ID
     * @param inline   是否内联语义
     * @param request  HTTP请求
     * @param response 文件流响应
     */
    private void stream(Long id, boolean inline, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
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
