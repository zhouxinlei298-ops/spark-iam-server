package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 认证尝试记录 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ClientAuthAttemptConvert {

    ClientAuthAttemptConvert INSTANCE = Mappers.getMapper(ClientAuthAttemptConvert.class);

    /**
     * clientAuthAttemptDto转换为ClientAuthAttempt
     *
     * @param clientAuthAttemptDto 认证尝试记录DTO对象
     * @return ClientAuthAttempt
     */
    ClientAuthAttempt convertClientAuthAttempt(ClientAuthAttemptDTO clientAuthAttemptDto);

    /**
     * clientAuthAttemptSaveDto转换为ClientAuthAttempt
     *
     * @param clientAuthAttemptSaveDto 认证尝试记录保存对象
     * @return ClientAuthAttempt
     */
    ClientAuthAttempt convertClientAuthAttempt(ClientAuthAttemptSaveDTO clientAuthAttemptSaveDto);

    /**
     * clientAuthAttemptUpdateDto转换为ClientAuthAttempt
     *
     * @param clientAuthAttemptUpdateDto 认证尝试记录更新对象
     * @return ClientAuthAttempt
     */
    ClientAuthAttempt convertClientAuthAttempt(ClientAuthAttemptUpdateDTO clientAuthAttemptUpdateDto);

    /**
     * ClientAuthAttempt转换为ClientAuthAttemptVO
     *
     * @param clientAuthAttempt 认证尝试记录DTO对象
     * @return ClientAuthAttemptVO
     */
    ClientAuthAttemptVO convertClientAuthAttemptVo(ClientAuthAttempt clientAuthAttempt);

    /**
     * clientAuthAttempt列表转换为ClientAuthAttemptVO列表
     *
     * @param clientAuthAttemptList 认证尝试记录列表
     * @return List<ClientAuthAttemptVO>
     */
    List<ClientAuthAttemptVO> convertClientAuthAttemptVoList(List<ClientAuthAttempt> clientAuthAttemptList);

    /**
     * 认证尝试记录分页对象转换为ClientAuthAttemptVO分页对象
     *
     * @param clientAuthAttemptPage 认证尝试记录分页对象
     * @return Page<ClientAuthAttemptVO>
     */
    Page<ClientAuthAttemptVO> convertClientAuthAttemptVoPage(Page<ClientAuthAttempt> clientAuthAttemptPage);
}
