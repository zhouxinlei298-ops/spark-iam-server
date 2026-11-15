package com.github.sparkzxl.oauth.protection.infrastructure.adapter;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldProjectionReader;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.operation.ProtectionSearchTokenPreparer;
import org.springframework.stereotype.Component;

/**
 * 保护投影只读端口适配器。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedFieldProjectionReaderAdapter implements ProtectedFieldProjectionReader {

    private final ProtectedFieldValueRepository projectionRepository;
    private final ProtectionSearchTokenPreparer searchTokenPreparer;

    public ProtectedFieldProjectionReaderAdapter(ProtectedFieldValueRepository projectionRepository,
                                                 ProtectionSearchTokenPreparer searchTokenPreparer) {
        this.projectionRepository = projectionRepository;
        this.searchTokenPreparer = searchTokenPreparer;
    }

    @Override
    public List<Long> findOwnerIdsByExactValue(String tenantId, String ownerType, String fieldCode, String plaintext) {
        if (plaintext == null) {
            throw new ProtectedWriteException("protected exact search plaintext is required");
        }
        String eqIdx = searchTokenPreparer.prepareExactToken(ownerType, fieldCode, plaintext);
        return projectionRepository.listByEqIdx(tenantId, ownerType, fieldCode, eqIdx).stream()
                .map(ProtectedFieldValue::getOwnerId)
                .collect(Collectors.toList());
    }

    @Override
    public Map<Long, String> maskedValues(String tenantId, String ownerType, Collection<Long> ownerIds,
                                          String fieldCode) {
        return projectionRepository.list(tenantId, ownerType, ownerIds, fieldCode).stream()
                .collect(Collectors.toMap(ProtectedFieldValue::getOwnerId, ProtectedFieldValue::getMaskedValue));
    }

    @Override
    public Map<String, String> maskedValuesByField(String tenantId, String ownerType, Long ownerId,
                                                   Collection<String> fieldCodes) {
        return projectionRepository.list(tenantId, ownerType, Collections.singletonList(ownerId)).stream()
                .filter(value -> fieldCodes.contains(value.getFieldCode()))
                .collect(Collectors.toMap(ProtectedFieldValue::getFieldCode, ProtectedFieldValue::getMaskedValue));
    }

    @Override
    public String maskedValue(String tenantId, String ownerType, Long ownerId, String fieldCode) {
        ProtectedFieldValue value = projectionRepository.get(tenantId, ownerType, ownerId, fieldCode);
        return value == null ? null : value.getMaskedValue();
    }

}
