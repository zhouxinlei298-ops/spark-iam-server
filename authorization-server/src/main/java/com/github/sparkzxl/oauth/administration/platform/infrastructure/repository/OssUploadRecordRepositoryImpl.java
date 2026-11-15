package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadRecordMapper;
import org.springframework.stereotype.Repository;

/**
 * description： 文件 仓储实现类
 *
 * @author charles.zhou
 * @see OssUploadRecordRepository
 * @since 2020/6/16 0016
 */
@Repository
@RequiredArgsConstructor
public class OssUploadRecordRepositoryImpl
        extends ServiceImpl<OssUploadRecordMapper, OssUploadRecord>
        implements OssUploadRecordRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadRecord selectByOriginalFilename(String originalFileName) {
        return baseMapper.selectOne(
                new LambdaQueryWrapper<OssUploadRecord>()
                        .eq(OssUploadRecord::getOriginalFileName, originalFileName)
                        .orderByAsc(OssUploadRecord::getId)
                        .last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadRecord selectByDigest(String fileDigest) {
        return baseMapper.selectOne(
                new LambdaQueryWrapper<OssUploadRecord>()
                        .eq(OssUploadRecord::getDigest, fileDigest)
                        .orderByAsc(OssUploadRecord::getId)
                        .last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteFile(String fileName) {
        LambdaQueryWrapper<OssUploadRecord> materialQueryWrapper = new LambdaQueryWrapper<>();
        materialQueryWrapper.eq(OssUploadRecord::getFileName, fileName);
        return baseMapper.delete(materialQueryWrapper) == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadRecord selectByFilePath(String filePath) {
        LambdaQueryWrapper<OssUploadRecord> materialQueryWrapper = new LambdaQueryWrapper<>();
        materialQueryWrapper
                .eq(OssUploadRecord::getFullPath, filePath)
                .orderByAsc(OssUploadRecord::getId)
                .last("limit 1");
        return baseMapper.selectOne(materialQueryWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<OssUploadRecord> fileMaterialPageList(
            int current, int size, String fileName, String contentType) {
        LambdaQueryWrapper<OssUploadRecord> materialQueryWrapper = new LambdaQueryWrapper<>();
        materialQueryWrapper.likeRight(
                StringUtils.isNotEmpty(fileName), OssUploadRecord::getFileName, fileName);
        return baseMapper.selectPage(new Page<>(current, size), materialQueryWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> findRegisteredObject(
            Long attachmentId, String tenantId, String ownerSubjectId) {
        return baseMapper.findRegisteredObject(attachmentId, tenantId, ownerSubjectId);
    }
}
