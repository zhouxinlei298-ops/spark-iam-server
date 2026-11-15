package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.io.InputStream;
import java.util.function.BiConsumer;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile;
import com.github.sparkzxl.core.entity.UploadFileModel;

/**
 * 附件操作 服务类
 *
 * @author zhouxinlei
 * @since 2022-02-22 16:27:00
 */
public interface FileOperateService {

    /**
     * 附件上传
     *
     * @param file 文件
     * @return UploadFileModel
     */
    UploadFileModel uploadFile(OssIncomingFile file);

    /**
     * 获取当前主体附件的短期访问地址。
     *
     * @param id 附件ID
     * @return 临时地址及到期时间
     */
    OssAttachmentAccessVO accessUrl(Long id);

    /**
     * 按附件ID鉴权下载。
     *
     * @param id       附件ID
     * @param receiver 同步消费文件字节及可信信息
     */
    void download(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver);

}
