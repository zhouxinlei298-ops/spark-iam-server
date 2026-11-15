package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRecordVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 文件分片 服务实现类
 *
 * @author zhouxinlei
 * @see FileChunkService
 * @since 2025-12-17 15:15:27
 */
@Service
public class FileChunkServiceImpl implements FileChunkService {

    private final OssUploadRecordRepository ossUploadRecordRepository;

    private final ObjectProvider<OssFileStorage> storage;

    private final AuthenticatedUserContext identity;

    /**
     * 装配受控OSS存储提供器，所有分片操作使用已登记会话及可信主体。
     *
     * @param records  附件记录仓储
     * @param storage  受控OSS存储的Spring延迟提供器
     * @param identity 可信租户及主体上下文
     */
    public FileChunkServiceImpl(
            OssUploadRecordRepository records,
            ObjectProvider<OssFileStorage> storage,
            AuthenticatedUserContext identity) {
        this.ossUploadRecordRepository = records;
        this.storage = storage;
        this.identity = identity;
    }

    private OssFileStorage storage() {
        OssFileStorage value = storage.getIfAvailable();
        if (value == null) {
            throw new IllegalStateException("受控OSS运行配置尚未启用");
        }
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> checkFileByMd5(String md5) {
        return storage().check(md5);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadTicket initMultipartUpload(OssUploadRequest request) {
        return storage().initialize(request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadFileModel mergeMultipartUpload(String md5) {
        return storage().complete(md5);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean abortMultipartUpload(String md5) {
        return storage().abort(md5);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OssUploadRecordVO> getFileList() {
        return ossUploadRecordRepository
                .list(
                        new LambdaQueryWrapper<OssUploadRecord>()
                                .eq(OssUploadRecord::getTenantId, identity.requiredTenantId())
                                .eq(OssUploadRecord::getOwnerSubjectId, identity.requiredSubject()))
                .stream()
                .map(this::toView)
                .collect(Collectors.toList());
    }

    private OssUploadRecordVO toView(OssUploadRecord record) {
        OssUploadRecordVO view = new OssUploadRecordVO();
        view.setId(record.getId());
        view.setMd5(record.getMd5());
        view.setFileName(record.getFileName());
        view.setOriginalFileName(record.getOriginalFileName());
        view.setObjectName(record.getObjectName());
        view.setDigest(record.getDigest());
        view.setFileType(record.getFileType());
        view.setFileBucket(record.getFileBucket());
        view.setSuffix(record.getSuffix());
        view.setFullPath(record.getFullPath());
        view.setSize(record.getSize());
        view.setCreatedAt(record.getCreatedAt());
        view.setTenantId(record.getTenantId());
        return view;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void downloadMultipartFile(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver) {
        storage().download(id, receiver);
    }
}
