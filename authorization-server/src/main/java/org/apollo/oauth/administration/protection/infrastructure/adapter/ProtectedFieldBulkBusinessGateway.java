package org.apollo.oauth.administration.protection.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.TableField;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.mapper.UserMapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseAuthMapper;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseMapper;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseSubjectMapper;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialUser;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.SocialUserMapper;
import org.apollo.oauth.protection.catalog.BusinessProtectedEntityRegistry;
import org.apollo.protection.sdk.exception.ProtectedWriteException;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
import org.apollo.protection.sdk.write.ProtectedFieldInput;
import org.apollo.oauth.protection.catalog.ProtectedEntityCatalog;
import org.apollo.oauth.protection.catalog.ProtectedEntityDescriptor;
import org.apollo.oauth.protection.task.application.service.ProtectionBulkBusinessGateway;
import org.springframework.stereotype.Component;

/**
 * 批量治理任务的宿主业务行访问实现。
 *
 * <p>按 {@code entityName} 解析业务类，通过业务 Mapper 按主键游标分页读取主体、读取或写回单个受保护字段。
 * 除目标字段外不改写其他业务列，也不触发保护写入、掩码回填或缓存刷新。</p>
 *
 * <p>所有访问都在调用方绑定的租户上下文内执行；仓储缺失、主体类型未登记或字段未映射时必须 fail-closed，
 * 不得退化为跨租户或全表扫描。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedFieldBulkBusinessGateway implements ProtectionBulkBusinessGateway {

    private static final String ID_COLUMN = "id";
    private static final int UNBOUNDED_LIMIT = 1000;

    private final ProtectedEntityCatalog catalog;
    private final Map<String, RowAccessor> accessors;

    /**
     * 创建宿主业务行访问实现。
     *
     * @param catalog                          保护实体目录
     * @param registry                         宿主实体注册表
     * @param scanner                          保护实体扫描器
     * @param userMapper                       用户 Mapper
     * @param socialUserMapper                 社交用户 Mapper
     * @param enterpriseMapper                 企业 Mapper
     * @param enterpriseAuthMapper             企业认证 Mapper
     * @param enterpriseSubjectMapper          企业基本户 Mapper
     */
    public ProtectedFieldBulkBusinessGateway(ProtectedEntityCatalog catalog,
                                             BusinessProtectedEntityRegistry registry,
                                             ProtectedEntityScanner scanner,
                                             UserMapper userMapper,
                                             SocialUserMapper socialUserMapper,
                                             EnterpriseMapper enterpriseMapper,
                                             EnterpriseAuthMapper enterpriseAuthMapper,
                                             EnterpriseSubjectMapper enterpriseSubjectMapper) {
        Map<Class<?>, BaseMapper<?>> mappers = new LinkedHashMap<>();
        mappers.put(User.class, userMapper);
        mappers.put(SocialUser.class, socialUserMapper);
        mappers.put(Enterprise.class, enterpriseMapper);
        mappers.put(EnterpriseAuth.class, enterpriseAuthMapper);
        mappers.put(EnterpriseSubject.class, enterpriseSubjectMapper);

        Map<String, RowAccessor> resolved = new LinkedHashMap<>();
        for (ProtectedEntityDescriptor entity : catalog.descriptors()) {
            Class<?> entityClass = registry.entityClass(entity.getEntityName());
            if (entityClass != null && mappers.containsKey(entityClass)) {
                resolved.put(entity.getOwnerType(),
                        new StaticEntityRowAccessor<>(mappers.get(entityClass), entityClass, scanner));
            }
        }
        this.accessors = resolved;
        this.catalog = catalog;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supports(String ownerType) {
        return accessor(ownerType) != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> nextOwnerIds(String ownerType, long cursorRecordId, int limit) {
        return requireAccessor(ownerType).nextIds(cursorRecordId, Math.max(1, Math.min(limit, UNBOUNDED_LIMIT)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countOwners(String ownerType) {
        return requireAccessor(ownerType).countOwners();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countProtectedFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
        return requireAccessor(ownerType)
                .countProtectedOwners(physicalColumn(ownerType, fieldCode), envelopePrefix);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countPlainFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
        return requireAccessor(ownerType)
                .countPlainOwners(physicalColumn(ownerType, fieldCode), envelopePrefix);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String readFieldValue(String ownerType, Long ownerId, String fieldCode) {
        if (ownerId == null) {
            throw new ProtectedWriteException("protected bulk owner id is required");
        }
        return requireAccessor(ownerType).readField(ownerId, fieldCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void writeFieldValue(String ownerType, Long ownerId, String fieldCode, String value) {
        if (ownerId == null) {
            throw new ProtectedWriteException("protected bulk owner id is required");
        }
        if (!requireAccessor(ownerType).writeField(ownerId, fieldCode, value)) {
            throw new ProtectedWriteException("protected bulk field write was rejected");
        }
    }

    private RowAccessor accessor(String ownerType) {
        return ownerType == null ? null : accessors.get(ownerType.trim());
    }

    private String physicalColumn(String ownerType, String fieldCode) {
        ProtectedEntityDescriptor descriptor = catalog.descriptors().stream()
                .filter(entity -> ownerType.equals(entity.getOwnerType()))
                .findFirst()
                .orElseThrow(() -> new ProtectedWriteException("protected bulk owner type is unsupported: " + ownerType));
        String fieldName = descriptor.getDescriptors().stream()
                .filter(field -> fieldCode.equals(field.getFieldCode()))
                .map(org.apollo.protection.sdk.descriptor.ProtectionDescriptor::getFieldName)
                .findFirst()
                .orElseThrow(() -> new ProtectedWriteException("protected bulk field is unsupported: " + fieldCode));
        return physicalColumn(requireAccessor(ownerType).entityClass(), fieldName);
    }

    private String physicalColumn(Class<?> entityClass, String fieldName) {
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

    private RowAccessor requireAccessor(String ownerType) {
        RowAccessor accessor = accessor(ownerType);
        if (accessor == null) {
            throw new ProtectedWriteException("protected bulk owner type is unsupported: " + ownerType);
        }
        return accessor;
    }

    /**
     * 单主体类型的数据行访问。
     */
    private interface RowAccessor {

        List<Long> nextIds(long cursorRecordId, int limit);

        Class<?> entityClass();

        long countOwners();

        long countProtectedOwners(String column, String envelopePrefix);

        long countPlainOwners(String column, String envelopePrefix);

        String readField(Long ownerId, String fieldCode);

        boolean writeField(Long ownerId, String fieldCode, String value);
    }

    /**
     * 静态业务实体行访问，按业务表主键游标推进。
     *
     * <p>直接使用业务 Mapper 而不是带缓存的仓储：批量任务只读写单列，治理期间不刷新、不复用业务缓存。</p>
     */
    private static final class StaticEntityRowAccessor<E> implements RowAccessor {

        private final BaseMapper<E> mapper;
        private final Class<E> entityClass;
        private final ProtectedEntityScanner scanner;

        private StaticEntityRowAccessor(BaseMapper<?> mapper, Class<?> entityClass, ProtectedEntityScanner scanner) {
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
        public Class<?> entityClass() {
            return entityClass;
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
    }

}
