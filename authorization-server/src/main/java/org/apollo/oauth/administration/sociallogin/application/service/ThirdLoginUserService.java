package org.apollo.oauth.administration.sociallogin.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserValidDTO;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;

/**
 * 第三方登录用户服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface ThirdLoginUserService {

    /**
     * 列表。
     *
     * @param thirdLoginUserDto 第三方登录用户请求参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ThirdLoginUserVO> list(ThirdLoginUserDTO thirdLoginUserDto);

    /**
     * 获取参数。
     *
     * @param thirdLoginUserDto 第三方登录用户请求参数
     * @return 结果对象
     */
    ThirdLoginUserVO getByParam(ThirdLoginUserDTO thirdLoginUserDto);

    /**
     * 分页。
     *
     * @param page              分页参数
     * @param thirdLoginUserDto 第三方登录用户请求参数
     * @return 分页结果
     */
    Page<ThirdLoginUserVO> page(Page<ThirdLoginUser> page, ThirdLoginUserDTO thirdLoginUserDto);

    /**
     * 分页账号。
     *
     * @param page                     分页参数
     * @param thirdLoginUserAccountDto 第三方登录用户账号请求参数
     * @return 分页结果
     */
    Page<ThirdLoginUserAccountVO> pageAccounts(Page<ThirdLoginUserAccountVO> page,
                                               ThirdLoginUserAccountDTO thirdLoginUserAccountDto);

    /**
     * get（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    ThirdLoginUserVO getById(Long id);

    /**
     * valid应用用户。
     *
     * @param thirdLoginUserValidDto 第三方登录用户Valid请求参数
     * @return 结果对象
     */
    ThirdLoginUserVO validAppByUser(ThirdLoginUserValidDTO thirdLoginUserValidDto);

    /**
     * 保存。
     *
     * @param thirdLoginUserSaveDto 第三方登录用户保存请求参数
     * @return 受影响行数
     */
    Long save(ThirdLoginUserSaveDTO thirdLoginUserSaveDto);

    /**
     * 更新（按主键）。
     *
     * @param thirdLoginUserUpdateDto 第三方登录用户更新请求参数
     * @return 受影响行数
     */
    Long updateById(ThirdLoginUserUpdateDTO thirdLoginUserUpdateDto);

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    boolean deleteById(Long id);
}
