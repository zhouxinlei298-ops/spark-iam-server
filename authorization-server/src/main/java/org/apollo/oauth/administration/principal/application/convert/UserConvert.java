package org.apollo.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.principal.application.model.UserDTO;
import org.apollo.oauth.administration.principal.application.model.UserPageVO;
import org.apollo.oauth.administration.principal.application.model.UserSaveDTO;
import org.apollo.oauth.administration.principal.application.model.UserUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.shared.domain.model.rpc.UserBasicInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 用户信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface UserConvert {

    UserConvert INSTANCE = Mappers.getMapper(UserConvert.class);

    /**
     * 持久化头像标量还原为结构化附件模型；兼容历史 URL 与稳定引用两种存量格式。
     *
     * @param stored 头像列原值
     * @return 附件模型集合
     */
    default java.util.List<com.github.sparkzxl.oss.attachment.UploadFileModel> mapAvatar(String stored) {
        String text = stored == null ? "" : stored.trim();
        if (text.isEmpty()) {
            return new java.util.ArrayList<>();
        }
        if (text.startsWith("[")) {
            return com.github.sparkzxl.oss.attachment.AttachmentModelJson.read(text);
        }
        com.github.sparkzxl.oss.attachment.UploadFileModel model = new com.github.sparkzxl.oss.attachment.UploadFileModel();
        String referenceId = com.github.sparkzxl.oss.attachment.UploadFileModel.referenceId(text);
        if (referenceId != null) {
            model.setAttachmentReference(com.github.sparkzxl.oss.attachment.UploadFileModel.REFERENCE_PREFIX + referenceId);
            model.setFileId(Long.parseLong(referenceId));
        } else {
            model.setFileUrl(text);
        }
        return new java.util.ArrayList<>(java.util.Collections.singletonList(model));
    }

    /**
     * 结构化头像转持久化标量；写入时剥离短期地址与到期时间。
     *
     * @param models 结构化头像集合
     * @return 稳定引用或地址标量
     */
    default String mapAvatar(java.util.List<com.github.sparkzxl.oss.attachment.UploadFileModel> models) {
        if (models == null || models.isEmpty() || models.get(0) == null) {
            return null;
        }
        com.github.sparkzxl.oss.attachment.UploadFileModel model = models.get(0);
        if (model.getAttachmentReference() != null && !model.getAttachmentReference().trim().isEmpty()) {
            return model.getAttachmentReference().trim();
        }
        Long fileId = model.attachmentId();
        if (fileId != null) {
            return com.github.sparkzxl.oss.attachment.UploadFileModel.referenceOf(fileId);
        }
        return model.getFileUrl() == null ? null : model.getFileUrl().trim();
    }

    /**
     * userDto转换为User
     *
     * @param userDto 用户信息DTO对象
     * @return User
     */
    User convertUser(UserDTO userDto);

    /**
     * userSaveDto转换为User
     *
     * @param userSaveDto 用户信息保存对象
     * @return User
     */
    User convertUser(UserSaveDTO userSaveDto);

    /**
     * userUpdateDto转换为User
     *
     * @param userUpdateDto 用户信息更新对象
     * @return User
     */
    User convertUser(UserUpdateDTO userUpdateDto);

    /**
     * User转换为UserVO
     *
     * @param user 用户信息DTO对象
     * @return UserVO
     */
    UserVO convertUserVo(User user);

    /**
     * user列表转换为UserVO列表
     *
     * @param userList 用户信息列表
     * @return List<UserVO>
     */
    List<UserVO> convertUserVoList(List<User> userList);

    /**
     * 用户信息分页对象转换为UserVO分页对象
     *
     * @param page 用户信息分页对象
     * @return Page<UserVO>
     */
    Page<UserPageVO> convertUserVoPage(Page<User> page);

    /**
     * User对象转换为UserInfo对象
     *
     * @param user 用户
     * @return UserBasicInfo
     */
    UserBasicInfo convertUserBasicInfo(User user);

    /**
     * User对象转换为UserDetailInfo对象
     *
     * @param user 用户
     * @return UserDetailInfo
     */
    org.apollo.oauth.administration.principal.application.model.UserDetailInfo convertUserDetailInfo1(User user);
}
