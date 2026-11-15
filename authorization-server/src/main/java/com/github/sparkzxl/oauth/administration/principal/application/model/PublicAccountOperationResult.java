package com.github.sparkzxl.oauth.administration.principal.application.model;

/**
 * 数据库提交的最小内部结果；不包含用户凭据、原始账号或外部响应正文。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public final class PublicAccountOperationResult {
    private final String resultCode;
    private final Long subjectId;

    /**
     * 构造固定结果分类，禁止将任意业务正文写入操作记录。
     *
     * @param resultCode 固定最小结果分类
     * @param subjectId  同租户固定内部主体标识
     */
    public PublicAccountOperationResult(String resultCode, Long subjectId) {
        if (!("ACTIVE".equals(resultCode) || "PENDING_APPROVAL".equals(resultCode)
                || "PASSWORD_RESET".equals(resultCode)) || subjectId == null || subjectId <= 0) {
            throw new IllegalArgumentException("invalid public account operation result");
        }
        this.resultCode = resultCode;
        this.subjectId = subjectId;
    }

    /**
     * 返回最小结果分类。
     *
     * @return 固定的最小结果分类
     */
    public String getResultCode() {
        return resultCode;
    }
    /**
     * 返回已提交主体标识。
     *
     * @return 操作已提交的内部主体标识
     */
    public Long getSubjectId() {
        return subjectId;
    }
}
