package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.io.InputStream;
import java.util.function.BiConsumer;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssDownloadInfo;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 现有附件入口委托受控存储，不在业务层读取隐式OSS目标。
 *
 * @author zhouxinlei
 * @see FileOperateService
 * @since 2026-10-07
 */
@Service
public class FileOperateServiceImpl implements FileOperateService {

    private final ObjectProvider<OssFileStorage> provider;

    /**
     * 装配受控OSS存储提供器，运行配置未启用时拒绝文件操作。
     *
     * @param provider 当前受控OSS存储的Spring延迟提供器
     */
    public FileOperateServiceImpl(ObjectProvider<OssFileStorage> provider) {
        this.provider = provider;
    }

    private OssFileStorage storage() {
        OssFileStorage storage = provider.getIfAvailable();
        if (storage == null) {
            throw new IllegalStateException("受控OSS运行配置尚未启用");
        }
        return storage;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadFileModel uploadFile(OssIncomingFile file) {
        if (file == null) {
            throw new IllegalArgumentException("上传参数不能为空");
        }
        return storage().upload(file);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssAttachmentAccessVO accessUrl(Long id) {
        return storage().accessUrl(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void download(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver) {
        storage().download(id, receiver);
    }

}
