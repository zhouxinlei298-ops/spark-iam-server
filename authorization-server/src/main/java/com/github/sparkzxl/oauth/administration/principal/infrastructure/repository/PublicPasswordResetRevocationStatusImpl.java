package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationStatus;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.springframework.stereotype.Repository;

/**
 * 撤销待办状态的只读适配；匿名恢复只获得固定分类，不获得内部执行细节。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Repository
public class PublicPasswordResetRevocationStatusImpl implements PublicPasswordResetRevocationStatus {
    private final PublicPasswordResetRevocationMapper mapper;

    /**
     * 复用待办专用 Mapper，不新增数据访问通道。
     *
     * @param mapper 撤销待办 Mapper
     */
    public PublicPasswordResetRevocationStatusImpl(PublicPasswordResetRevocationMapper mapper) {
        this.mapper = mapper;
    }

    /** {@inheritDoc} */
    @Override
    public String status(String tenantId, String flowId) {
        if (tenantId == null || flowId == null) {
            return null;
        }
        PublicPasswordResetRevocation row = mapper.find(tenantId, flowId);
        return row == null ? null : row.getStatus();
    }
}
