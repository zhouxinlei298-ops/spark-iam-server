package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.core.base.result.R;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket;
import com.github.sparkzxl.oss.entity.FileUploadInfo;
import com.github.sparkzxl.oss.entity.UploadUrlsInfo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.UploadPartDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRecordVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileChunkService;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.web.bind.annotation.*;

/**
 * 附件上传 前端控制器
 *
 * @author zhouxinlei
 * @since 2022-02-22
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_chunk")
@Valid
@Api(tags = "附件分片上传管理")
@RequiredArgsConstructor
public class FileChunkController {

    private final FileChunkService fileChunkService;

    /**
     * 查询当前主体的会话状态，摘要提示不用于全局去重。
     *
     * @param md5 兼容参数名，值为会话标识或摘要提示
     * @return 归属校验后的上传进度
     */
    @GetMapping("/multipart/check")
    public R<Map<String, Object>> checkFileByMd5(@RequestParam(value = "md5") String md5) {
        return R.success(fileChunkService.checkFileByMd5(md5));
    }

    /**
     * 转换HTTP文件声明，返回服务端会话标识与短期上传地址。
     *
     * @param fileUploadInfo 原文件声明及续传会话ID
     * @return 服务端会话ID与短期上传地址
     */
    @ApiOperation(value = "初始化文件分片上传", httpMethod = "POST", response = UploadUrlsInfo.class)
    @PostMapping("/multipart/init")
    public R<UploadUrlsInfo> initMultiPartUpload(@RequestBody FileUploadInfo fileUploadInfo) {
        log.info("初始化分片上传任务");
        if (fileUploadInfo == null
                || fileUploadInfo.getSize() == null
                || fileUploadInfo.getChunkSize() == null
                || fileUploadInfo.getChunkCount() == null) {
            throw new IllegalArgumentException("上传声明不能为空");
        }
        OssUploadRequest command = new OssUploadRequest(
                fileUploadInfo.getOriginFileName(),
                fileUploadInfo.getSize(),
                fileUploadInfo.getChunkSize(),
                fileUploadInfo.getChunkCount(),
                fileUploadInfo.getMd5(),
                fileUploadInfo.getUploadId());
        OssUploadTicket ticket = fileChunkService.initMultipartUpload(command);
        return R.success(new UploadUrlsInfo().setUploadId(ticket.getSessionId()).setUrls(ticket.getUrls()));
    }

    /**
     * 服务端接片：校验票据与分片声明后流式转发单片到内网OSS。
     *
     * <p>仅服务端中转传输方式消费；URL 即凭据，由签名保证短期有效性。
     * 成功响应 {@code {"etag": "..."}}；失败按 {@code OssPartRelayRejectException}
     * 的固定 HTTP 语义映射。</p>
     *
     * @param request     接片请求参数（session/part/expires/sig 查询串）
     * @param httpRequest 包含分片字节的HTTP请求
     * @return 供应商 ETag
     * @throws IOException 读取请求体失败
     */
    @PutMapping("/multipart/part")
    @ApiOperation(value = "服务端接片", httpMethod = "PUT")
    public Map<String, Object> uploadPart(
            @ModelAttribute UploadPartDTO request, HttpServletRequest httpRequest) throws IOException {
        // 上游可能以 chunked 传输（无 Content-Length）：-1 交给服务端按会话声明与流计数双重校验。
        long declaredContentLength = httpRequest.getContentLengthLong();
        String etag =
                fileChunkService.uploadPart(
                        request, httpRequest.getInputStream(), declaredContentLength);
        return Collections.singletonMap("etag", etag);
    }

    /**
     * 验证并登记会话中的完整文件。
     *
     * @param md5 兼容HTTP参数名，实际仅用作当前主体的会话查询提示
     * @return 已验证并登记的附件信息
     */
    @ApiOperation(value = "合并上传文件", httpMethod = "POST", response = UploadFileModel.class)
    @PostMapping("/multipart/merge")
    public R<UploadFileModel> mergeMultipartUpload(@RequestParam(value = "md5") String md5) {
        return R.success(fileChunkService.mergeMultipartUpload(md5));
    }

    /**
     * 取消未完成的上传会话。
     *
     * @param md5 兼容HTTP参数名，实际仅用作当前主体的会话查询提示
     * @return 当前会话取消结果
     */
    @ApiOperation(value = "中止分片上传", httpMethod = "POST", response = Boolean.class)
    @PostMapping("/multipart/abort")
    public R<Boolean> abortMultipartUpload(@RequestParam(value = "md5") String md5) {
        return R.success(fileChunkService.abortMultipartUpload(md5));
    }

    /**
     * 鉴权后按请求区间流式下载当前主体附件。
     *
     * @param id       附件主键
     * @param request  包含可选Range头的HTTP请求
     * @param response 文件字节及状态码的HTTP响应
     */
    @GetMapping("/download/{id}")
    public void downloadMultipartFile(@PathVariable Long id, HttpServletRequest request, HttpServletResponse response) {
        BiConsumer<OssDownloadInfo, InputStream> downloadInfoInputStreamBiConsumer =
                (info, input) -> OssDownloadResponses.write(info, input, request, response);
        fileChunkService.downloadMultipartFile(id, downloadInfoInputStreamBiConsumer);
    }

    /**
     * 查询当前主体拥有的附件列表。
     *
     * @return 经归属筛选的附件列表
     */
    @ApiOperation(value = "文件列表", httpMethod = "POST", response = UploadUrlsInfo.class)
    @GetMapping("/list")
    public R<List<OssUploadRecordVO>> getFileList() {
        return R.success(fileChunkService.getFileList());
    }
}
