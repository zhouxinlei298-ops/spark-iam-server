package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.annotation.ApiLimit;
import com.github.sparkzxl.core.base.result.R;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.FileUploadDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 附件上传 前端控制器
 *
 * @author zhouxinlei
 * @since 2022-02-22
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/file_operate")
@Valid
@Api(tags = "附件上传管理")
public class FileOperateController {

    /**
     * 文件操作 服务类
     */
    private final FileOperateService fileOperateService;

    /**
     * 文件批量上传
     *
     * @param fileUploadDTO 文件
     * @return List<UploadFileModel>
     * @author zhouxinlei
     * @since 2022-02-22
     */
    @ApiOperation(value = "文件上传", httpMethod = "POST", response = UploadFileModel.class)
    @ApiLimit(key = "upload", permitsPerSecond = 1, message = "上传文件过于频繁，请稍等10秒再尝试上传文件")
    @PostMapping("/upload")
    public R<UploadFileModel> uploadFile(@Validated FileUploadDTO fileUploadDTO) {
        MultipartFile file = fileUploadDTO.getFile();
        if (file == null) {
            throw new IllegalArgumentException("文件不能为空");
        }
        OssIncomingFile incomingFile = new OssIncomingFile(file.getOriginalFilename(),
                file.getSize(),
                file::getInputStream);
        return R.success(fileOperateService.uploadFile(incomingFile));
    }

}
