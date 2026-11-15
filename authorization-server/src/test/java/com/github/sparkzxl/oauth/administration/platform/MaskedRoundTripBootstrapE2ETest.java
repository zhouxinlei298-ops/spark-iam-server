package com.github.sparkzxl.oauth.administration.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealApplicationService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC0DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.EnterpriseService;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.bootstrap.IamServerApplication;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 掩码回传引导分支本地 E2E 演练
 * </p>
 *
 * <p>以真实装配（描述符注册、Embedded 保护服务、投影存储）复现 2026-10-27 的
 * protection_value_422 场景：详情按掩码回显联系方式，调用方未改动时掩码原样回传，
 * 另一空字段首次写入触发 save 引导分支。修复后掩码回传字段应被保留、新值正常保护。
 * 企业侧同步演练 {@code updateEnterpriseWithProtection} 新增的引导门。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
@SpringBootTest(
        classes = IamServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "logging.config=classpath:protection/logback-embedded-e2e.xml",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.cloud.service-registry.auto-registration.enabled=false",
                "dubbo.enabled=false",
                "dubbo.registry.address=N/A",
                "dubbo.metadata-report.address=N/A",
                "dubbo.protocol.port=-1",
                "dubbo.application.qos-enable=false",
                "seata.enabled=false"
        })
@ActiveProfiles("local")
@Transactional
@EnabledIfEnvironmentVariable(named = "APOLLO_UCENTER_PROTECTION_E2E", matches = "true")
@Import(MaskedRoundTripBootstrapE2ETest.DrillConfiguration.class)
class MaskedRoundTripBootstrapE2ETest {

    /**
     * 演练只注入进程内调用方身份；调用方准入登记表与揭示链路保持真实装配。
     */
    @TestConfiguration
    static class DrillConfiguration {
        @Bean
        @Primary
        RevealCallerProvider inProcessRevealCaller() {
            return () -> RevealCallerProvider.IN_PROCESS_CALLER;
        }
    }

    @Autowired
    private UserService userService;

    @Autowired
    private EnterpriseService enterpriseService;

    @Autowired
    private ProtectedFieldRevealApplicationService revealService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EnterpriseRepository enterpriseRepository;

    @Autowired
    private ProtectedFieldValueRepository protectedFieldValueRepository;

    @AfterEach
    void clearRequestContext() {
        RequestLocalContextHolder.remove();
    }

    /**
     * 用户侧演练：无邮箱用户首次写入邮箱 + 掩码手机号原样回传（昨天 422 的精确载荷形态）。
     */
    @Test
    void maskedPhoneRoundTripWithFirstEmailWriteRoutesThroughBootstrap() {
        RequestLocalContextHolder.setTenantId("master");
        String unique = Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        String username = "masked_e2e_" + unique;
        String rawPhone = "138" + String.format("%08d", Math.abs(System.currentTimeMillis() % 100_000_000L));
        Long userId = userService.save(newUser(username, rawPhone, null));
        assertThat(userId).isNotNull();

        // 建档后只有手机号投影；详情回显掩码手机号与空邮箱
        UserVO detail = userService.getById(userId);
        String maskedPhone = detail.getPhoneNumber();
        assertThat(maskedPhone).isEqualTo(rawPhone.substring(0, 3) + "****" + rawPhone.substring(7));
        assertThat(detail.getEmail()).isNullOrEmpty();
        assertThat(projectionFieldCodes(userId)).containsExactly(ProtectedFieldCode.USER_PHONE);

        // 复现报错载荷：掩码手机号未改动原样回传 + 新邮箱首次写入
        String newEmail = "masked-e2e-" + unique.toLowerCase(Locale.ROOT) + "@example-invalid.test";
        userService.updateById(userUpdate(userId, username, maskedPhone, newEmail));

        // 手机号密文未被掩码覆盖，邮箱已保护；精确查询仍命中原手机号
        User stored = userRepository.getByTenantIdAndUsername("master", username);
        assertThat(stored.getPhoneNumber()).startsWith("adp:v1:").doesNotContain(maskedPhone);
        assertThat(stored.getEmail()).startsWith("adp:v1:").doesNotContain(newEmail);
        assertThat(userService.getByPhoneNumber(rawPhone).getId()).isEqualTo(userId);

        // 回显：掩码手机号保持不变，新邮箱按掩码返回
        UserVO after = userService.getById(userId);
        assertThat(after.getPhoneNumber()).isEqualTo(maskedPhone);
        assertThat(after.getEmail()).isNotBlank().doesNotContain(newEmail.substring(0, newEmail.indexOf('@')));
        assertThat(projectionFieldCodes(userId))
                .containsExactlyInAnyOrder(ProtectedFieldCode.USER_PHONE, ProtectedFieldCode.USER_EMAIL);

        // 揭示还原出原始手机号与新邮箱
        assertThat(revealValues(userId, ProtectedFieldCode.USER_PHONE, ProtectedFieldCode.USER_EMAIL))
                .containsExactlyInAnyOrder(rawPhone, newEmail);
    }

    /**
     * 二次编辑回归：全部字段已有投影，掩码回传走 update 协议整体保留。
     */
    @Test
    void secondEditRoundTripsAllMasksThroughUpdateProtocol() {
        RequestLocalContextHolder.setTenantId("master");
        String unique = Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        String username = "masked_e2e2_" + unique;
        String rawPhone = "137" + String.format("%08d", Math.abs(System.currentTimeMillis() % 100_000_000L));
        String rawEmail = "masked-e2e2-" + unique.toLowerCase(Locale.ROOT) + "@example-invalid.test";
        Long userId = userService.save(newUser(username, rawPhone, rawEmail));

        UserVO first = userService.getById(userId);
        // 全掩码回传：不改动任何联系方式
        userService.updateById(userUpdate(userId, username, first.getPhoneNumber(), first.getEmail()));

        User stored = userRepository.getByTenantIdAndUsername("master", username);
        assertThat(stored.getPhoneNumber()).startsWith("adp:v1:").doesNotContain(first.getPhoneNumber());
        assertThat(stored.getEmail()).startsWith("adp:v1:").doesNotContain(first.getEmail());
        assertThat(revealValues(userId, ProtectedFieldCode.USER_PHONE, ProtectedFieldCode.USER_EMAIL))
                .containsExactlyInAnyOrder(rawPhone, rawEmail);
    }

    /**
     * 企业侧演练：空联系人邮箱首次写入 + 掩码联系人手机号回传走新增引导门。
     */
    @Test
    void enterpriseMaskedContactRoundTripWithFirstEmailWrite() {
        RequestLocalContextHolder.setTenantId("master");
        String unique = Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        String socialCreditCode = "E2EMSK" + String.format("%011d", Math.abs(System.currentTimeMillis() % 1_000_000_000_000L));
        String rawPhone = "136" + String.format("%08d", Math.abs(System.currentTimeMillis() % 100_000_000L));
        assertThat(enterpriseService.save(new EnterpriseSaveDTO()
                .setEnterpriseName("掩码回传演练企业-" + unique)
                .setSocialCreditCode(socialCreditCode)
                .setContactName("演练联系人")
                .setContactPhone(rawPhone))).isTrue();

        Enterprise saved = enterpriseRepository.list(new LambdaQueryWrapper<Enterprise>()
                .eq(Enterprise::getSocialCreditCode, socialCreditCode)).get(0);
        com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseVO detail = enterpriseService.getById(saved.getId());
        String maskedPhone = detail.getContactPhone();
        assertThat(maskedPhone).isNotBlank().doesNotContain(rawPhone);
        assertThat(detail.getContactEmail()).isNullOrEmpty();

        // 掩码联系人手机号回传 + 联系人邮箱首次写入
        String newEmail = "enterprise-e2e-" + unique.toLowerCase(Locale.ROOT) + "@example-invalid.test";
        assertThat(enterpriseService.updateById(new EnterpriseUpdateDTO()
                .setId(saved.getId())
                .setEnterpriseName("掩码回传演练企业-" + unique)
                .setSocialCreditCode(socialCreditCode)
                .setContactName("演练联系人")
                .setContactPhone(maskedPhone)
                .setContactEmail(newEmail))).isTrue();

        Enterprise stored = enterpriseRepository.getById(saved.getId());
        assertThat(stored.getContactPhone()).startsWith("adp:v1:").doesNotContain(maskedPhone);
        assertThat(stored.getContactEmail()).startsWith("adp:v1:").doesNotContain(newEmail);
        List<ProtectedFieldValue> projections = protectedFieldValueRepository.list("master",
                ProtectionOwnerType.Code.ENTERPRISE, Collections.singletonList(saved.getId()));
        assertThat(projections)
                .extracting(ProtectedFieldValue::getFieldCode)
                .containsExactlyInAnyOrder(ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE,
                        ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL);
    }

    private List<String> projectionFieldCodes(Long userId) {
        return protectedFieldValueRepository.list("master", ProtectionOwnerType.Code.USER,
                        Collections.singletonList(userId))
                .stream().map(ProtectedFieldValue::getFieldCode).collect(java.util.stream.Collectors.toList());
    }

    private List<String> revealValues(Long userId, String... fieldCodes) {
        ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
        command.setOwnerType(ProtectionOwnerType.Code.USER);
        command.setOwnerIds(Collections.singletonList(userId));
        command.setFieldCodes(java.util.Arrays.asList(fieldCodes));
        command.setPurpose(ProtectedFieldPurpose.SEND_NOTIFICATION);
        command.setReason("masked round-trip bootstrap drill");
        command.setCorrelationId("masked-e2e-" + System.currentTimeMillis());
        ProtectedFieldRevealResult revealed = revealService.reveal(command);
        assertThat(revealed.getItems()).allSatisfy(item ->
                assertThat(item.getErrorCode().name()).isEqualTo("OK"));
        return revealed.getItems().stream().map(ProtectedFieldRevealItemResult::getValue)
                .collect(java.util.stream.Collectors.toList());
    }

    private UserSaveDTO newUser(String username, String rawPhone, String rawEmail) {
        UserSaveDTO dto = new UserSaveDTO()
                .setUserType("master")
                .setRbacModel("RBAC0")
                .setUsername(username)
                .setName("掩码回传演练")
                .setNickname(username)
                .setPassword("Mask" + UUID.randomUUID().toString().replace("-", "") + "!A1")
                .setEmail(rawEmail)
                .setPhoneNumber(rawPhone)
                .setStatus(true);
        dto.setRbacData(new RBACDTO().setRbac0(new RBAC0DTO()));
        return dto;
    }

    private UserUpdateDTO userUpdate(Long userId, String username, String maskedPhone, String email) {
        UserUpdateDTO dto = new UserUpdateDTO()
                .setUserType("master")
                .setRbacModel("RBAC0")
                .setUsername(username)
                .setName("掩码回传演练")
                .setNickname(username)
                .setEmail(email)
                .setPhoneNumber(maskedPhone)
                .setStatus(true);
        dto.setRbacData(new RBACDTO().setRbac0(new RBAC0DTO()));
        dto.setId(userId);
        return dto;
    }
}
