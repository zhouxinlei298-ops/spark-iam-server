package org.apollo.oauth.administration.sociallogin.application.convert;

import java.util.List;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserVO;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 三方登录用户 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
@Mapper
public interface ThirdLoginUserConvert {

    ThirdLoginUserConvert INSTANCE = Mappers.getMapper(ThirdLoginUserConvert.class);

    /**
     * thirdLoginUserDto转换为ThirdLoginUser
     *
     * @param thirdLoginUserDto 三方登录用户DTO对象
     * @return ThirdLoginUser
     */
    ThirdLoginUser convertThirdLoginUser(ThirdLoginUserDTO thirdLoginUserDto);

    /**
     * 转换第三方登录用户。
     *
     * @param thirdLoginUserSaveDto 第三方登录用户保存请求参数
     * @return 处理结果
     */
    ThirdLoginUser convertThirdLoginUser(ThirdLoginUserSaveDTO thirdLoginUserSaveDto);

    /**
     * 转换第三方登录用户。
     *
     * @param thirdLoginUserUpdateDto 第三方登录用户更新请求参数
     * @return 处理结果
     */
    ThirdLoginUser convertThirdLoginUser(ThirdLoginUserUpdateDTO thirdLoginUserUpdateDto);


    /**
     * ThirdLoginUser转换为ThirdLoginUserVO
     *
     * @param thirdLoginUser 三方登录用户DTO对象
     * @return ThirdLoginUserVO
     */
    ThirdLoginUserVO convertThirdLoginUserVo(ThirdLoginUser thirdLoginUser);

    /**
     * thirdLoginUser列表转换为ThirdLoginUserVO列表
     *
     * @param thirdLoginUserList 三方登录用户列表
     * @return List<ThirdLoginUserVO>
     */
    List<ThirdLoginUserVO> convertThirdLoginUserVoList(List<ThirdLoginUser> thirdLoginUserList);

}
