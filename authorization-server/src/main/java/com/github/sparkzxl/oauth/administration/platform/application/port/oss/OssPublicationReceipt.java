package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetReceipt;

/**
 * 数据库事务回执；目标版本不可跨目标比较，也不代表实例生效。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public final class OssPublicationReceipt {

    private final long taskId;

    private final long publicationVersion;

    private final String publicationStatus;

    private final List<OssPublicationTargetReceipt> targets;

    /**
     * 构造单个目标的发布任务回执。
     *
     * @param task    已登记发布任务ID
     * @param version 当前记录或任务的乐观锁版本
     * @param status  发布任务状态
     */
    public OssPublicationReceipt(long task, long version, String status) {
        this(task, version, status, Collections.emptyList());
    }

    private OssPublicationReceipt(
            long task, long version, String status, List<OssPublicationTargetReceipt> targets) {
        this.taskId = task;
        this.publicationVersion = version;
        this.publicationStatus = status;
        this.targets = Collections.unmodifiableList(new ArrayList<>(targets));
    }

    /**
     * 将多个独立目标的任务回执汇总为一次管理操作结果。
     *
     * @param values 各目标发布回执
     * @return 聚合后的多目标发布回执
     */
    public static OssPublicationReceipt batch(List<OssPublicationTargetReceipt> values) {
        return new OssPublicationReceipt(
                0, 0, values.isEmpty() ? "NO_TARGET" : "TARGETS_QUEUED", values);
    }
}
