package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;

/**
 * description：文件 仓储类
 *
 * @author charles.zhou
 * @since 2020/6/16 0016
 */
public interface OssUploadRecordRepository extends IService<OssUploadRecord> {

    /**
     * 根据文件名查询文件
     *
     * @param originalFileName 原始文件名
     * @return AttachmentUploadRecord
     */
    OssUploadRecord selectByOriginalFilename(String originalFileName);

    /**
     * 根据文件摘要文件
     *
     * @param fileDigest 文件摘要
     * @return AttachmentUploadRecord
     */
    OssUploadRecord selectByDigest(String fileDigest);

    /**
     * 删除文件记录
     *
     * @param fileName 文件名
     * @return boolean
     */
    boolean deleteFile(String fileName);

    /**
     * 根据文件路径查询附件记录
     *
     * @param filePath 文件路径
     * @return AttachmentUploadRecord
     */
    OssUploadRecord selectByFilePath(String filePath);

    /**
     * 分页查询附件列表
     *
     * @param current     当前页
     * @param size        页面大小
     * @param fileName    文件名
     * @param contentType 媒体类型
     * @return Page<AttachmentUploadRecord>
     */
    Page<OssUploadRecord> fileMaterialPageList(
            int current, int size, String fileName, String contentType);

    /**
     * 读取清理时必须保留的已登记最终对象。
     *
     * @param attachmentId   已登记附件主键
     * @param tenantId       经过认证的租户标识
     * @param ownerSubjectId 经过认证的归属主体
     * @return 最终对象名列表，无匹配记录时为空
     */
    List<String> findRegisteredObject(Long attachmentId, String tenantId, String ownerSubjectId);
}
