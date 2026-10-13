package org.apollo.oauth.administration.organization.application.service;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.application.model.OrganizationDTO;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.protection.sdk.context.TenantResolver;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import org.apollo.protection.sdk.exception.ProtectionPreparationException;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.apollo.protection.sdk.projection.DefaultProtectedReadProjectionHandler;
import org.apollo.protection.sdk.projection.ProtectedFieldProjection;
import org.apollo.protection.sdk.projection.ProtectedFieldValueStore;
import org.apollo.protection.sdk.spring.ProtectedOperation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 组织用户列表受保护字段投影测试。
 *
 * <p>固定 `organizationUserList` 的读取语义：声明 USER 主体保护投影后，
 * 手机号与邮箱只回填掩码；缺少投影时回填 null，禁止把 {@code adp:v1:} 密文当作安全值下发。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-24
 */
class OrganizationUserListMaskedProjectionTest {

    private static final String USER_OWNER_TYPE = ProtectionOwnerType.USER.getCode();
    private static final String PROTECTED_CIPHERTEXT_PHONE = "adp:v1:QURQdXNlclBob25l";
    private static final String PROTECTED_CIPHERTEXT_EMAIL = "adp:v1:QURQdXNlckVtYWls";

    /**
     * 验证组织用户列表已声明 USER 主体读取投影，且不启用明文查询条件准备。
     */
    @Test
    void declaresUserProtectedReadOnOrganizationUserList() throws Exception {
        Method method = OrganizationServiceImpl.class.getMethod("organizationUserList", OrganizationDTO.class);

        ProtectedOperation annotation = method.getAnnotation(ProtectedOperation.class);

        assertNotNull(annotation, "organizationUserList 必须通过 @ProtectedOperation 声明读取投影");
        assertEquals(ProtectionOwnerType.Code.USER, annotation.ownerType());
        assertFalse(annotation.query(), "组织用户列表没有明文精确条件，不应启用 query 条件准备");
    }

    /**
     * 验证 USER 目录的 fieldName 能回填到 UserVO：业务列密文被替换为掩码。
     */
    @Test
    void backfillsMaskedPhoneAndEmailIntoUserVo() {
        DefaultProtectedReadProjectionHandler handler = projectionHandler("tenant-a");
        List<UserVO> userVoList = Arrays.asList(
                new UserVO().setId(101L).setUsername("user-a")
                        .setPhoneNumber(PROTECTED_CIPHERTEXT_PHONE).setEmail(PROTECTED_CIPHERTEXT_EMAIL),
                new UserVO().setId(102L).setUsername("user-b")
                        .setPhoneNumber(PROTECTED_CIPHERTEXT_PHONE).setEmail(PROTECTED_CIPHERTEXT_EMAIL));

        handler.project(USER_OWNER_TYPE, userVoList);

        assertEquals("138****8000", userVoList.get(0).getPhoneNumber());
        assertEquals("u***@example.com", userVoList.get(0).getEmail());
        assertEquals("139****9000", userVoList.get(1).getPhoneNumber());
        assertEquals("v***@example.com", userVoList.get(1).getEmail());
        assertFalse(userVoList.get(0).getPhoneNumber().contains("adp:v1:"));
    }

    /**
     * 验证缺少投影的主体回填 null，业务密文不会作为安全值下发。
     */
    @Test
    void clearsProtectedCiphertextWhenProjectionIsMissing() {
        DefaultProtectedReadProjectionHandler handler = projectionHandler("tenant-a");
        List<UserVO> userVoList = Collections.singletonList(new UserVO().setId(999L)
                .setPhoneNumber(PROTECTED_CIPHERTEXT_PHONE).setEmail(PROTECTED_CIPHERTEXT_EMAIL));

        handler.project(USER_OWNER_TYPE, userVoList);

        assertNull(userVoList.get(0).getPhoneNumber());
        assertNull(userVoList.get(0).getEmail());
    }

    /**
     * 验证缺少租户上下文时 fail-closed，不返回未投影的用户列表。
     */
    @Test
    void failsClosedWithoutTenantContext() {
        DefaultProtectedReadProjectionHandler handler = projectionHandler(null);
        List<UserVO> userVoList = Collections.singletonList(new UserVO().setId(101L)
                .setPhoneNumber(PROTECTED_CIPHERTEXT_PHONE));

        assertThrows(ProtectionPreparationException.class, () -> handler.project(USER_OWNER_TYPE, userVoList));
        assertEquals(PROTECTED_CIPHERTEXT_PHONE, userVoList.get(0).getPhoneNumber());
    }

    /**
     * 构造使用真实保护目录与实体注册的读投影处理器。
     *
     * @param tenantId 当前租户标识，传 null 表示缺少租户上下文
     * @return 读投影处理器
     */
    private DefaultProtectedReadProjectionHandler projectionHandler(String tenantId) {
        ProtectedEntityScanner scanner = new ProtectedEntityScanner();
        scanner.register(User.class, new JsonProtectionDescriptorLoader().descriptorsByOwnerType(USER_OWNER_TYPE));
        TenantResolver tenantResolver = () -> tenantId;
        return new DefaultProtectedReadProjectionHandler(projectionStore(), scanner, tenantResolver);
    }

    /**
     * 构造只提供读取能力的投影存储测试替身。
     *
     * @return 投影存储
     */
    private ProtectedFieldValueStore projectionStore() {
        return new ProtectedFieldValueStore() {
            @Override
            public List<ProtectedFieldProjection> find(String tenantId, String ownerType, Long ownerId) {
                return find(tenantId, ownerType, Collections.singletonList(ownerId));
            }

            @Override
            public List<ProtectedFieldProjection> find(String tenantId, String ownerType, Collection<Long> ownerIds) {
                List<ProtectedFieldProjection> projections = new ArrayList<>();
                for (Long ownerId : ownerIds) {
                    if (Long.valueOf(101L).equals(ownerId)) {
                        projections.add(projection(101L, "PHONE", "138****8000"));
                        projections.add(projection(101L, "EMAIL", "u***@example.com"));
                    }
                    if (Long.valueOf(102L).equals(ownerId)) {
                        projections.add(projection(102L, "PHONE", "139****9000"));
                        projections.add(projection(102L, "EMAIL", "v***@example.com"));
                    }
                }
                return projections;
            }

            @Override
            public void replace(String tenantId, String ownerType, Long ownerId, PreparedProtection prepared) {
                throw new UnsupportedOperationException("投影写入不在本测试范围");
            }

            @Override
            public void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes) {
                throw new UnsupportedOperationException("投影删除不在本测试范围");
            }
        };
    }

    /**
     * 构造一条不含明文和业务密文的投影记录。
     *
     * @param ownerId     主体ID
     * @param fieldCode   保护字段编码
     * @param maskedValue 掩码值
     * @return 投影记录
     */
    private ProtectedFieldProjection projection(Long ownerId, String fieldCode, String maskedValue) {
        return new ProtectedFieldProjection(ownerId, fieldCode, maskedValue, "eq-idx-" + ownerId + "-" + fieldCode,
                "provider-1", "v1", 1, 1);
    }
}
