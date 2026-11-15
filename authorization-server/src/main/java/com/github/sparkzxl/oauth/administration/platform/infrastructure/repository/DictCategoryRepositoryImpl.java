package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictCategoryRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DictCategory;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.DictCategoryMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 数据字典类别 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Repository
public class DictCategoryRepositoryImpl extends ServiceImpl<DictCategoryMapper, DictCategory> implements DictCategoryRepository {

}
