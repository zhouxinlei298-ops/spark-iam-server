package com.github.sparkzxl.oauth.iam.authorization.application.model;

import lombok.Data;

/**
 * <p>
 * 签名密钥运行期手动收敛结果，不含任何密钥材料。
 * </p>
 *
 * <p>0006 第 5.3 节契约：managed=false 或刷新失败时返回 {@code refreshed=false}
 * 而非 500；{@code lastRefreshError} 为稳定错误类型名（无失败时为 null）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@Data
public class IamSignKeyRuntimeRefreshVO {
    /** 本节点是否完成了运行期快照刷新。 */
    private boolean refreshed;
    /** 刷新后快照首位（ACTIVE 私钥）的 kid；未刷新时为 null。 */
    private String activeKid;
    /** 刷新后快照键数量（ACTIVE + RETIRED 公钥）；未刷新时为 null。 */
    private Integer keyCount;
    /** 最近一次刷新失败的稳定错误类型；无失败时为 null。 */
    private String lastRefreshError;

    /**
     * 构建未刷新结果（provider 缺席或刷新失败）。
     *
     * @param lastRefreshError 最近错误类型，可为 null
     * @return refreshed=false 的结果
     */
    public static IamSignKeyRuntimeRefreshVO notRefreshed(String lastRefreshError) {
        IamSignKeyRuntimeRefreshVO vo = new IamSignKeyRuntimeRefreshVO();
        vo.refreshed = false;
        vo.lastRefreshError = lastRefreshError;
        return vo;
    }
}
