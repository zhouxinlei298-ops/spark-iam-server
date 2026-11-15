package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadSessionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import org.springframework.stereotype.Repository;

/**
 * 文件分片上传会话 仓储实现类
 *
 * @author zhouxinlei
 * @see OssUploadSessionRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssUploadSessionRepositoryImpl
        extends ServiceImpl<OssUploadSessionMapper, OssUploadSession>
        implements OssUploadSessionRepository {
}
