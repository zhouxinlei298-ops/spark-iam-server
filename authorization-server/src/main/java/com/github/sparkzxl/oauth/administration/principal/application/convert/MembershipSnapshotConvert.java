package com.github.sparkzxl.oauth.administration.principal.application.convert;

import java.util.List;

import com.github.sparkzxl.core.entity.UploadFileModel;
import com.github.sparkzxl.oauth.administration.principal.domain.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 关联只读投影与既有 HTTP/RBAC 展示契约之间的映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Mapper
public interface MembershipSnapshotConvert {
    MembershipSnapshotConvert INSTANCE = Mappers.getMapper(MembershipSnapshotConvert.class);

    /**
     * 结构化头像转持久化标量；快照仅保留稳定引用或地址，不携带短期签名。
     *
     * @param models 结构化头像集合
     * @return 稳定引用或地址标量
     */
    default String mapAvatar(java.util.List<UploadFileModel> models) {
        if (models == null || models.isEmpty() || models.get(0) == null) {
            return null;
        }
        UploadFileModel model = models.get(0);
        if (model.getAttachmentReference() != null && !model.getAttachmentReference().trim().isEmpty()) {
            return model.getAttachmentReference().trim();
        }
        Long fileId = model.attachmentId();
        if (fileId != null) {
            return com.github.sparkzxl.core.entity.UploadFileModel.referenceOf(fileId);
        }
        return model.getFileUrl() == null ? null : model.getFileUrl().trim();
    }

    /**
     * 持久化头像标量还原为结构化附件模型；兼容历史 URL 与稳定引用。
     *
     * @param stored 头像列原值
     * @return 附件模型集合
     */
    default java.util.List<com.github.sparkzxl.core.entity.UploadFileModel> mapAvatar(String stored) {
        String text = stored == null ? "" : stored.trim();
        if (text.isEmpty()) {
            return new java.util.ArrayList<>();
        }
        if (text.startsWith("[")) {
            return com.github.sparkzxl.oss.attachment.AttachmentModelJson.read(text);
        }
        com.github.sparkzxl.core.entity.UploadFileModel model = new com.github.sparkzxl.core.entity.UploadFileModel();
        String referenceId = com.github.sparkzxl.core.entity.UploadFileModel.referenceId(text);
        if (referenceId != null) {
            model.setAttachmentReference(com.github.sparkzxl.core.entity.UploadFileModel.REFERENCE_PREFIX + referenceId);
            model.setFileId(Long.parseLong(referenceId));
        } else {
            model.setFileUrl(text);
        }
        return new java.util.ArrayList<>(java.util.Collections.singletonList(model));
    }

    /**
     * 转换成员用户投影。
     *
     * @param value 成员用户只读投影
     * @return 供既有 HTTP/RBAC 契约展示的用户视图；入参为 null 时返回 null
     */
    UserVO user(MemberSnapshot value);

    /**
     * 批量转换成员用户投影。
     *
     * @param values 成员用户只读投影列表
     * @return 按入参顺序转换的用户视图列表；入参为 null 时返回 null
     */
    List<UserVO> users(List<MemberSnapshot> values);

    /**
     * 转换角色关联投影。
     *
     * @param value 角色关联只读投影
     * @return 供既有 RBAC 契约展示的角色信息；入参为 null 时返回 null
     */
    RoleInfo role(RoleMembershipSnapshot value);

    /**
     * 批量转换角色关联投影。
     *
     * @param values 角色关联只读投影列表
     * @return 按入参顺序转换的角色信息列表；入参为 null 时返回 null
     */
    List<RoleInfo> roles(List<RoleMembershipSnapshot> values);

    /**
     * 转换岗位关联投影。
     *
     * @param value 岗位关联只读投影
     * @return 供既有 RBAC 契约展示的岗位信息；入参为 null 时返回 null
     */
    StationInfo station(StationMembershipSnapshot value);

    /**
     * 批量转换岗位关联投影。
     *
     * @param values 岗位关联只读投影列表
     * @return 按入参顺序转换的岗位信息列表；入参为 null 时返回 null
     */
    List<StationInfo> stations(List<StationMembershipSnapshot> values);

    /**
     * 转换企业关联投影。
     *
     * @param value 企业关联只读投影
     * @return 供既有 RBAC 契约展示的企业信息；入参为 null 时返回 null
     */
    EnterpriseInfo enterprise(EnterpriseMembershipSnapshot value);
}
