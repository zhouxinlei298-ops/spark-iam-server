package com.github.sparkzxl.oauth.administration.platform.domain.model.dict;

import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;

/**
 * 保护 applicationType 字典与 {@link AppTypeEnum} 的镜像关系。
 *
 * <p>applicationType 字典不是自由扩展的业务字典：每一项都是协议语义枚举的展示镜像
 * （SERVER=机密客户端、PC/APP/WAP=公共客户端+PKCE 回调约束），应用保存按枚举硬校验。
 * 镜像与枚举漂移会让向导/应用管理出现「可选不可存」的选项（002 演练 L-20）。</p>
 *
 * <p>规则：新增必须命中枚举码且编码=取值（镜像身份）；更新不得变更编码/取值（展示信息可调）；
 * 镜像行禁止删除；整类清除禁止。业务文案走 ArgumentException（BaseException 保留消息）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
public final class ApplicationTypeDictionaryPolicy {

    /** applicationType 字典类别码 */
    public static final String DICTIONARY_TYPE = "applicationType";

    private ApplicationTypeDictionaryPolicy() {
    }

    /**
     * 判断类别是否为应用类型镜像。
     *
     * @param dataType 字典类别
     * @return 是否镜像类别
     */
    public static boolean isMirror(String dataType) {
        return DICTIONARY_TYPE.equals(dataType);
    }

    /**
     * 新增镜像行校验：取值必须命中枚举码且编码=取值。
     *
     * @param dataType 字典类别
     * @param dataCode 数据编码
     * @param dataValue 数据取值
     */
    public static void assertCreatable(String dataType, String dataCode, String dataValue) {
        if (!isMirror(dataType)) {
            return;
        }
        if (!isEnumCode(dataValue)) {
            throw new ArgumentException("应用类型字典必须与内置协议枚举对齐，不允许新增枚举之外的取值「"
                    + StringUtils.defaultString(dataValue) + "」（SERVER/PC/APP/WAP）");
        }
        if (!Objects.equals(StringUtils.trimToEmpty(dataCode), StringUtils.trimToEmpty(dataValue))) {
            throw new ArgumentException("应用类型字典的数据编码必须与数据值一致（镜像身份）");
        }
    }

    /**
     * 更新镜像行校验：编码/取值身份不变，展示信息（名称/排序/状态/备注）可调。
     *
     * @param originalType 原字典类别
     * @param originalCode 原数据编码
     * @param originalValue 原数据取值
     * @param updatedType 新字典类别
     * @param updatedCode 新数据编码
     * @param updatedValue 新数据取值
     */
    public static void assertMirrorIdentityUnchanged(
            String originalType, String originalCode, String originalValue,
            String updatedType, String updatedCode, String updatedValue) {
        if (!isMirror(originalType)) {
            return;
        }
        if (changed(originalCode, updatedCode) || changed(originalValue, updatedValue)) {
            throw new ArgumentException("应用类型字典的编码与取值为协议枚举镜像，不允许变更；仅名称/排序/状态等展示信息可调");
        }
    }

    /**
     * 删除镜像行校验：枚举镜像行禁止删除（镜像完整性由代码与种子维护）。
     *
     * @param dataType 字典类别
     */
    public static void assertDeletable(String dataType) {
        if (isMirror(dataType)) {
            throw new ArgumentException("应用类型字典为协议枚举镜像，不允许删除；如需调整请修改展示信息");
        }
    }

    private static boolean isEnumCode(String dataValue) {
        String normalized = StringUtils.trimToEmpty(dataValue).toLowerCase();
        for (AppTypeEnum value : AppTypeEnum.values()) {
            if (Objects.equals(value.getCode(), normalized)) {
                return true;
            }
        }
        return false;
    }

    private static boolean changed(String original, String updated) {
        return !Objects.equals(StringUtils.trimToEmpty(original), StringUtils.trimToEmpty(updated));
    }
}
