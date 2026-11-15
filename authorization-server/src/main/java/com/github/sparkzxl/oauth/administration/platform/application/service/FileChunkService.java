package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRecordVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket;
import com.github.sparkzxl.core.entity.UploadFileModel;

/**
 * 文件分片 服务类
 *
 * @author zhouxinlei
 * @since 2022-02-22 16:27:00
 */
public interface FileChunkService {

    /**
     * 检查文件是否存在
     *
     * @param md5 MD5
     * @return Map<String, Object>
     */
    Map<String, Object> checkFileByMd5(String md5);

    /**
     * 初始化分片上传
     *
     * @param request 文件上传声明
     * @return OssUploadTicket
     */
    OssUploadTicket initMultipartUpload(OssUploadRequest request);

    /**
     * 合并上传文件
     *
     * @param md5 MD5
     * @return String
     */
    UploadFileModel mergeMultipartUpload(String md5);

    /**
     * 中止分片上传
     *
     * @param md5 MD5
     * @return boolean
     */
    boolean abortMultipartUpload(String md5);

    /**
     * 文件列表
     *
     * @return List<OssUploadRecordVO>
     */
    List<OssUploadRecordVO> getFileList();

    /**
     * 通过分片下载文件
     *
     * @param id       文件ID
     * @param receiver 同步消费文件字节及可信信息
     */
    void downloadMultipartFile(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver);
}
