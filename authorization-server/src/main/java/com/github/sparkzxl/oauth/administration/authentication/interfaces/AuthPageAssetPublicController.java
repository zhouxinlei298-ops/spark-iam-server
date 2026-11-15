package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.authentication.application.service.AuthPageAssetSecurityService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPageApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 认证页受控资产 HTTP 接口
 * </p>
 * <p>
 * 上传走统一 JSON 响应；资产输出保持原始二进制响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@RestController
public class AuthPageAssetPublicController {

    private final AuthPageAssetSecurityService service;
    private final TenantAuthPageApplicationService tenantAuthPageApplicationService;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * AuthPageAssetPublicController构造器。
     *
     * @param service                        服务参数
     * @param tenantAuthPageApplicationService 认证页品牌应用服务参数
     * @param currentTenantProvider            当前租户读取端口参数
     */
    public AuthPageAssetPublicController(AuthPageAssetSecurityService service,
                                         TenantAuthPageApplicationService tenantAuthPageApplicationService,
                                         CurrentTenantProvider currentTenantProvider) {
        this.service = service;
        this.tenantAuthPageApplicationService = tenantAuthPageApplicationService;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 上传。
     *
     * @param type 类型参数
     * @param file 文件参数
     * @return 键值对结果
     */
    @ResponseResult
    @PostMapping("/admin/tenant/auth-page-assets")
    public Map<String, Object> upload(@RequestParam String type, @RequestParam MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        result.put("assetId", service.upload(type, file).getId());
        return result;
    }

    /**
     * 删除未被认证页草稿与发布版本引用的资产；仍被引用时返回业务错误。
     *
     * @param assetId 资产主键
     * @return 处理结果
     */
    @ResponseResult
    @HttpRequestLog("删除认证页受控资产")
    @DeleteMapping("/admin/tenant/auth-page-assets/{assetId}")
    public Boolean delete(@PathVariable long assetId) {
        tenantAuthPageApplicationService.deleteAsset(currentTenantProvider.currentTenantId(), assetId);
        return true;
    }

    /**
     * 获取。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/public/auth-assets/{id}")
    public ResponseEntity<byte[]> get(@PathVariable long id) {
        TenantAuthPageAsset asset = service.publicAsset(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(asset.getMimeType()))
                .contentLength(asset.getContent().length)
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; img-src 'self'; sandbox")
                .eTag("\"" + asset.getSha256() + "\"")
                .body(asset.getContent());
    }
}
