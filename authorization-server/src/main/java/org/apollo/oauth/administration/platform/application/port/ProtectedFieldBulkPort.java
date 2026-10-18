package org.apollo.oauth.administration.platform.application.port;

import java.util.List;

/** 业务 owner 提供的批量字段访问；调用方维持原租户上下文，缺失映射必须失败关闭。 */
public interface ProtectedFieldBulkPort {
    List<Long> nextIds(long cursorRecordId, int limit);
    long countOwners();
    long countProtectedOwners(String column, String envelopePrefix);
    long countPlainOwners(String column, String envelopePrefix);
    String readField(Long ownerId, String fieldCode);
    boolean writeField(Long ownerId, String fieldCode, String value);
    String physicalColumn(String fieldName);
}
