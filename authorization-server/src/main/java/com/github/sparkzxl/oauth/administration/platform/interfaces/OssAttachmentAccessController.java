package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.core.base.result.R;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
     * 按当前租户及主体校验归属后下载原始附件。
     *
     * @param id       附件ID
     * @param request  HTTP请求
     * @param response 文件流响应
     */
    @GetMapping("/download")
    @ApiOperation("按附件ID下载")
    public void download(@RequestParam Long id,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        BiConsumer<OssDownloadInfo, InputStream> downloadInfoInputStreamBiConsumer =
                (info, input) -> OssDownloadResponses.write(info, input, request, response);
        fileOperateService.download(id, downloadInfoInputStreamBiConsumer);
    }
}
