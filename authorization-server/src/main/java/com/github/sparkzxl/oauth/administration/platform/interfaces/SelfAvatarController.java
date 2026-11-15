package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.annotation.ApiLimit;
import com.github.sparkzxl.core.base.result.R;
import com.github.sparkzxl.core.util.ArgumentAssert;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.FileUploadDTO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人头像上传使用登录租户，与管理面普通文件上传分离。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 14:13:27
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/me/avatar")
public class SelfAvatarController {

    private final FileOperateService fileOperateService;

    /**
     * 校验实际内容并登记当前主体的附件。
     *
     * @param request 当前主体上传的头像文件
     * @return 已登记的附件信息
     */
    @ApiLimit(key = "upload", permitsPerSecond = 1, message = "上传文件过于频繁，请稍后重试")
    @PostMapping("/upload")
    public R<UploadFileModel> upload(@Validated FileUploadDTO request) {
        ArgumentAssert.notNull(request.getFile(), "文件不能为空");
        ArgumentAssert.isTrue(
                !request.getFile().isEmpty() && request.getFile().getSize() <= 2 * 1024 * 1024,
                "头像文件不能为空且不能超过 2MB");
        ArgumentAssert.isTrue(
                java.util.Arrays.asList("image/png", "image/jpeg", "image/jpg", "image/webp")
                        .contains(request.getFile().getContentType()),
                "头像仅支持 PNG、JPEG 或 WebP");
        return R.success(
                fileOperateService.uploadFile(
                        new com.github.sparkzxl.oauth.administration.platform.application.model
                                .OssIncomingFile(
                                request.getFile().getOriginalFilename(),
                                request.getFile().getSize(),
                                request.getFile()::getInputStream)));
    }
}
