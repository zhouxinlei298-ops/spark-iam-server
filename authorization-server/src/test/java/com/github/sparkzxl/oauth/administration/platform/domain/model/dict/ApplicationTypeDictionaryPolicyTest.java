package com.github.sparkzxl.oauth.administration.platform.domain.model.dict;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.sparkzxl.core.support.ArgumentException;
import org.junit.jupiter.api.Test;

/**
 * applicationType 字典镜像守护规则测试。
 *
 * <p>002 演练 L-20：镜像与 AppTypeEnum 漂移会让向导/应用管理出现「可选不可存」选项。
 * 本测试锁定：新增命中枚举码、镜像身份一致、更新不可变更身份、镜像行禁删。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
class ApplicationTypeDictionaryPolicyTest {

    @Test
    void creatableAcceptsEnumCodeWithMatchingIdentity() {
        assertThatCode(() -> ApplicationTypeDictionaryPolicy.assertCreatable(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "server", "server"))
                .doesNotThrowAnyException();
    }

    @Test
    void creatableRejectsNonEnumValue() {
        assertThatThrownBy(() -> ApplicationTypeDictionaryPolicy.assertCreatable(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "rehearsal_type", "rehearsal_type"))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不允许新增枚举之外的取值");
    }

    @Test
    void creatableRejectsIdentityMismatch() {
        assertThatThrownBy(() -> ApplicationTypeDictionaryPolicy.assertCreatable(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "SERVER", "server"))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("数据编码必须与数据值一致");
    }

    @Test
    void nonMirrorTypeIsUntouched() {
        assertThatCode(() -> ApplicationTypeDictionaryPolicy.assertCreatable("workOrderType", "anything", "anything"))
                .doesNotThrowAnyException();
    }

    @Test
    void mirrorIdentityMustStayUnchangedOnUpdate() {
        assertThatCode(() -> ApplicationTypeDictionaryPolicy.assertMirrorIdentityUnchanged(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "server", "server",
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "server", "server"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> ApplicationTypeDictionaryPolicy.assertMirrorIdentityUnchanged(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "server", "server",
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, "server2", "server"))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不允许变更");
    }

    @Test
    void mirrorRowDeletionIsBlocked() {
        assertThatThrownBy(() -> ApplicationTypeDictionaryPolicy.assertDeletable(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不允许删除");
        assertThatCode(() -> ApplicationTypeDictionaryPolicy.assertDeletable("workOrderType"))
                .doesNotThrowAnyException();
    }

    @Test
    void trimTolerantIdentityComparison() {
        assertThatCode(() -> ApplicationTypeDictionaryPolicy.assertCreatable(
                ApplicationTypeDictionaryPolicy.DICTIONARY_TYPE, " server ", "server"))
                .doesNotThrowAnyException();
    }
}
