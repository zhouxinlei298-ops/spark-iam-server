package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.application.application.model.ApiResourceVO;
import org.apollo.oauth.administration.application.application.model.ApplicationProtocolProfileVO;
import org.apollo.oauth.administration.application.infrastructure.entity.ApiResource;

/**
 * <p>
 * 资源目录与应用绑定只读服务。
 * </p>
 *
 * <p>前端只通过本服务读取"当前应用能用哪些 resource"，不再维护本地常量。读取沿用运行期同一份
 * fail-closed 契约（{@code ApplicationProtocolProfileQuery}）：缺失、停用或非法配置一律为空，
 * 不做默认值回落。本服务只读，不提供缓存与写入语义。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public interface ApplicationResourceCatalogService {

    /**
     * 查询应用的协议 profile 与当前有效资源绑定。
     *
     * @param appId 应用标识
     * @return 展示对象；未登记、停用或配置非法时返回 {@code null}（fail-closed，不得回落默认）
     */
    ApplicationProtocolProfileVO protocolProfile(String appId);

    /**
     * 分页查询资源目录。
     *
     * @param page           分页参数
     * @param resourceScope  资源范围过滤；为空时不限制
     * @param enabled        启用状态过滤；为空时不限制
     * @param keyword        资源 URI 关键字；为空时不限制
     * @return 分页结果
     */
    Page<ApiResourceVO> resourcePage(Page<ApiResource> page, String resourceScope, Boolean enabled,
                                     String keyword);

    /**
     * 列出资源目录中的全部资源（用于下拉选择）。
     *
     * @param resourceScope 资源范围过滤；为空时不限制
     * @return 资源列表
     */
    List<ApiResourceVO> resourceList(String resourceScope);
}
