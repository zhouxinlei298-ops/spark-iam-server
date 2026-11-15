package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.io.InputStream;
import java.util.Map;
import java.util.function.BiConsumer;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket;
import com.github.sparkzxl.core.entity.UploadFileModel;

/**
 * 传输无关的附件存储端口，远端目标及会话在基础设施内固定。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest
 * @since 2026-10-07
 */
public interface OssFileStorage {

    /**
     * 验证真实文件内容并登记当前主体的附件。
     *
     * @param file 原始文件名、大小声明与字节源
     * @return 已登记的附件信息及短期读取地址
     */
    UploadFileModel upload(OssIncomingFile file);

    /**
     * 校验文件声明并创建或续用固定目标的上传会话。
     *
     * @param request 经过HTTP参数校验的文件声明或管理请求
     * @return 服务端会话标识及短期上传地址
     */
    OssUploadTicket initialize(OssUploadRequest request);

    /**
     * 按当前租户及主体读取上传进度。
     *
     * @param hint 仅当前租户和主体可查询的会话或摘要提示
     * @return 当前会话状态、真实分片和已完成附件信息
     */
    Map<String, Object> check(String hint);

    /**
     * 完成会话，回读实际文件并登记验证后的最终对象。
     *
     * @param hint 仅当前租户和主体可查询的会话或摘要提示
     * @return 验证并登记的附件信息及短期读取地址
     */
    UploadFileModel complete(String hint);

    /**
     * 取消当前主体未完成的会话并保留后续清理证据。
     *
     * @param hint 仅当前租户和主体可查询的会话或摘要提示
     * @return 取消成功或会话不存在时返回true
     */
    boolean abort(String hint);

    /**
     * 按附件ID校验归属和读取权限，重新生成短期地址。
     *
     * @param id 当前主体拥有的附件ID
     * @return 临时地址及到期时间
     */
    OssAttachmentAccessVO accessUrl(Long id);

    /**
     * 鉴权后同步消费当前主体附件的字节流。
     *
     * @param id       当前主体拥有的附件主键
     * @param receiver 在流关闭之前同步消费可信文件信息和字节的回调
     */
    void download(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver);

}
