package com.github.sparkzxl.oauth.administration.principal.domain.query;

import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.domain.model.*;

/**
 * principal 提供的同步关联读取，供成员展示使用；沿用原 SQL 过滤，缺失为空，数据源异常直接传播。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public interface EnterpriseMemberQuery {

    /**
     * 查询与企业关系标识关联且未删除的用户。
     *
     * @param socialCreditCodeList 企业统一社会信用代码列表，对应关系记录的 relation_id
     * @return 按数据源返回顺序构成的不可变用户投影列表；无匹配时返回空列表
     */
    List<MemberSnapshot> userListBySocialCreditCodeList(List<String> socialCreditCodeList);
}
