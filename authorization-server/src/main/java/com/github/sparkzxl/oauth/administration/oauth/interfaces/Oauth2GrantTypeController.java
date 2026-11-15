package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.iam.core.oauth2.ExtensionGrantDescriptor;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.oauth.application.model.GrantTypeOptionVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * OAuth2 授权类型元数据能力接口。返回后端权威支持的授权类型集合及其分类标记，
 * 供前端配置授权模式时作为唯一数据源，取代数据字典。
 *
 * <p>数据来自 IDM 扩展授权基建：当前运行时支持的标准授权来自 {@link OAuth2Grant} 常量，
 * 扩展授权来自已注册的 {@link ExtensionAuthorizationGrantHandler} 描述符。
 * 标准授权在前，扩展授权在后；以 grant 值去重，扩展描述符不覆盖标准授权。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/oauth2-grant-type")
@Api(tags = {"OAuth2授权类型元数据"})
public class Oauth2GrantTypeController {

    private static final List<OAuth2Grant> STANDARD_GRANTS = Stream.of(
            OAuth2Grant.AUTHORIZATION_CODE,
            OAuth2Grant.CLIENT_CREDENTIALS,
            OAuth2Grant.REFRESH_TOKEN).collect(Collectors.toList());

    private final ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows;

    /**
     * Oauth2GrantTypeController构造器。
     *
     * @param extensionGrantFlows extension授权许可流程参数
     */
    public Oauth2GrantTypeController(ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows) {
        this.extensionGrantFlows = extensionGrantFlows;
    }

    /**
     * 选项。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "查询支持的授权类型可选项", httpMethod = "GET", response = GrantTypeOptionVO.class)
    @GetMapping("/options")
    public List<GrantTypeOptionVO> options() {
        // 以 grant 值去重，保证标准授权在前、扩展授权在后且互不覆盖
        Map<String, GrantTypeOptionVO> options = new LinkedHashMap<>();
        for (OAuth2Grant grant : STANDARD_GRANTS) {
            options.put(grant.value(), standardOption(grant));
        }
        if (extensionGrantFlows != null) {
            extensionGrantFlows.orderedStream()
                    .filter(Objects::nonNull)
                    .map(ExtensionAuthorizationGrantHandler::descriptor)
                    .filter(Objects::nonNull)
                    .forEach(descriptor -> {
                        String type = descriptor.grantType().value();
                        if (!options.containsKey(type)) {
                            options.put(type, extensionOption(descriptor));
                        }
                    });
        }
        return new ArrayList<>(options.values());
    }

    private GrantTypeOptionVO standardOption(OAuth2Grant grant) {
        return new GrantTypeOptionVO()
                .setType(grant.value())
                .setDisplayName(grant.displayName())
                .setStandard(true)
                .setRefreshTokenEnabled(OAuth2Grant.AUTHORIZATION_CODE.equals(grant));
    }

    private GrantTypeOptionVO extensionOption(ExtensionGrantDescriptor descriptor) {
        String displayName = descriptor.displayName();
        return new GrantTypeOptionVO()
                .setType(descriptor.grantType().value())
                .setDisplayName(displayName != null ? displayName : descriptor.grantType().value())
                .setStandard(false)
                .setRefreshTokenEnabled(descriptor.issuancePolicy().refreshTokenEnabled());
    }
}
