package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.TableField;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import com.github.sparkzxl.protection.sdk.write.ProtectedFieldInput;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort;

/**
 * 业务领域内部通用行适配器，保留单字段读写及 MyBatis 租户拦截。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
final class StaticProtectedFieldBulkAdapter<E> implements ProtectedFieldBulkPort {

    private static final String ID_COLUMN = "id";

    private final BaseMapper<E> mapper;
    private final Class<E> entityClass;
    private final ProtectedEntityScanner scanner;

    StaticProtectedFieldBulkAdapter(BaseMapper<?> mapper, Class<?> entityClass, ProtectedEntityScanner scanner) {
        @SuppressWarnings("unchecked")
        BaseMapper<E> typedMapper = (BaseMapper<E>) mapper;
        @SuppressWarnings("unchecked")
        Class<E> typedClass = (Class<E>) entityClass;
        this.mapper = typedMapper;
        this.entityClass = typedClass;
        this.scanner = scanner;
    }

    @Override
    public List<Long> nextIds(long cursorRecordId, int limit) {
        List<E> rows = mapper.selectList(new QueryWrapper<E>().select(ID_COLUMN)
                .gt(ID_COLUMN, cursorRecordId).orderByAsc(ID_COLUMN).last("LIMIT " + limit));
        List<Long> ids = new ArrayList<>(rows.size());
        for (E row : rows) {
            ids.add(ownerId(row));
        }
        return ids;
    }

    @Override
    public long countOwners() {
        Long count = mapper.selectCount(new QueryWrapper<E>().isNotNull(ID_COLUMN));
        return count == null ? 0L : count;
    }

    @Override
    public long countProtectedOwners(String column, String envelopePrefix) {
        Long count = mapper.selectCount(protectedQuery(column, envelopePrefix));
        return count == null ? 0L : count;
    }

    @Override
    public long countPlainOwners(String column, String envelopePrefix) {
        Long count = mapper.selectCount(new QueryWrapper<E>().isNotNull(column).ne(column, "")
                .notLikeRight(column, envelopePrefix));
        return count == null ? 0L : count;
    }

    private QueryWrapper<E> protectedQuery(String column, String envelopePrefix) {
        return new QueryWrapper<E>().isNotNull(column).ne(column, "").likeRight(column, envelopePrefix);
    }

    @Override
    public String readField(Long ownerId, String fieldCode) {
        E row = mapper.selectById(ownerId);
        if (row == null) {
            return null;
        }
        for (ProtectedFieldInput input : scanner.collectInputs(row)) {
            if (fieldCode.equals(input.getFieldCode())) {
                return input.getPlaintext();
            }
        }
        return null;
    }

    @Override
    public boolean writeField(Long ownerId, String fieldCode, String value) {
        E row = newInstance();
        writeOwnerId(row, ownerId);
        scanner.writeValue(row, fieldCode, value);
        return mapper.updateById(row) == 1;
    }

    private E newInstance() {
        try {
            return entityClass.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new ProtectedWriteException("protected bulk entity requires a no-arg constructor: "
                    + entityClass.getName());
        }
    }

    private Long ownerId(E row) {
        try {
            Method getter = entityClass.getMethod("getId");
            Object value = getter.invoke(row);
            if (!(value instanceof Long)) {
                throw new ProtectedWriteException("protected bulk entity id must be Long: "
                        + entityClass.getName());
            }
            return (Long) value;
        } catch (ReflectiveOperationException exception) {
            throw new ProtectedWriteException("protected bulk entity requires getId: " + entityClass.getName());
        }
    }

    private void writeOwnerId(E row, Long ownerId) {
        try {
            Method setter = entityClass.getMethod("setId", Long.class);
            setter.invoke(row, ownerId);
        } catch (ReflectiveOperationException exception) {
            throw new ProtectedWriteException("protected bulk entity requires setId: " + entityClass.getName());
        }
    }
    @Override
    public String physicalColumn(String fieldName) {
        Class<?> current = entityClass;
        while (current != null && current != Object.class) {
            try {
                Field field = current.getDeclaredField(fieldName);
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField != null && !tableField.value().trim().isEmpty()) {
                    return tableField.value().trim();
                }
                return camelToSnake(field.getName());
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new ProtectedWriteException("protected bulk field is unmapped: " + fieldName);
    }

    private String camelToSnake(String value) {
        return value.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }

}
