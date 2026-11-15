package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;

/**
 * OSS配置发布任务 仓储类
 *
 * @author zhouxinlei
 * @since 2026-10-06 15:28:24
 */
public interface OssConfigPublicationRepository extends IService<OssConfigPublication> {

    /**
     * 查询同一目标的幂等请求，不读取跨目标任务。
     *
     * @param targetId  发布目标ID
     * @param requestId 幂等标识
     * @return 已登记任务，不存在时返回null
     */
    OssConfigPublication findRequest(long targetId, String requestId);

    /**
     * 读取目标最新已分配版本的任务；旧版本重试不能获得执行租约。
     *
     * @param targetId 发布目标ID
     * @param version  最新分配版本
     * @return 最新任务
     */
    OssConfigPublication findVersion(long targetId, long version);

    /**
     * 将未确认的旧任务标记为被新版本取代，保留已发布历史。
     *
     * @param targetId         发布目标ID
     * @param version          最新分配版本
     * @param supersededStatus 被取代状态编码
     * @param pendingStatus    待发布状态编码
     * @param publishingStatus 发布中状态编码
     * @param failedStatus     失败状态编码
     */
    void supersedeOlder(long targetId, long version, String supersededStatus,
                        String pendingStatus, String publishingStatus, String failedStatus);

    /**
     * 读取历史已发布快照内容，配置归属在Java层精确解析。
     *
     * @param publishedStatus 已发布状态编码
     * @param afterId         游标主键，首次扫描传0
     * @param limit           单批读取数量
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<OssConfigPublication> findPublishedPayloads(String publishedStatus,
                                                     long afterId, int limit);
}
