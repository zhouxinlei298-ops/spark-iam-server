package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * B2 业务适配层：消费代码生成仓储，不改写生成骨架。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@Service
public class AuthPageAssetSecurityService {
    private static final long MAX_SIZE = 2L * 1024L * 1024L;
    private final TenantAuthPageAssetRepository repository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * AuthPageAssetSecurityService构造器。
     *
     * @param repository            repository参数
     * @param currentTenantProvider 当前租户提供方参数
     */
    public AuthPageAssetSecurityService(TenantAuthPageAssetRepository repository,
                                        CurrentTenantProvider currentTenantProvider) {
        this.repository = repository;
        this.currentTenantProvider = currentTenantProvider;
    }

    private static boolean allowedMime(String mime) {
        return "image/png".equals(mime) || "image/jpeg".equals(mime) || "image/webp".equals(mime);
    }

    private static byte[] sha256(byte[] content) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(content);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean magic(byte[] b, String mime) {
        if (b.length < 12) return false;
        if ("image/png".equals(mime)) return b[0] == (byte) 137 && b[1] == 80 && b[2] == 78 && b[3] == 71;
        if ("image/jpeg".equals(mime)) return b[0] == (byte) 255 && b[1] == (byte) 216 && b[2] == (byte) 255;
        return b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(64);
        for (byte b : bytes) out.append(String.format("%02x", b));
        return out.toString();
    }

    /**
     * 上传。
     *
     * @param type 类型参数
     * @param file 文件参数
     * @return 分页结果
     */
    /** 允许的公开资产类型：认证页 Logo、背景与应用图标（同为租户公开展示资源）。 */
    private static final java.util.Set<String> ALLOWED_ASSET_TYPES = new java.util.HashSet<>(java.util.Arrays.asList("LOGO", "BACKGROUND", "ICON"));

    public TenantAuthPageAsset upload(String type, MultipartFile file) {
        String tenant = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenant) || file == null || file.isEmpty() || file.getSize() > MAX_SIZE || !ALLOWED_ASSET_TYPES.contains(type))
            throw new IllegalArgumentException("认证页资产请求非法");
        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!("image/png".equals(mime) || "image/jpeg".equals(mime) || "image/webp".equals(mime)))
            throw new IllegalArgumentException("仅允许 PNG、JPEG、WebP");
        try {
            byte[] content = file.getBytes();
            if (content.length > MAX_SIZE) throw new IllegalArgumentException("认证页资产请求非法");
            if (!magic(content, mime)) throw new IllegalArgumentException("MIME 与内容不匹配");
            TenantAuthPageAsset asset = new TenantAuthPageAsset()
                    .setTenantId(tenant).setAssetType(type).setMimeType(mime)
                    .setContentLength((long) content.length)
                    .setSha256(hex(MessageDigest.getInstance("SHA-256").digest(content)))
                    .setContent(content);
            if (!repository.save(asset)) throw new IllegalStateException("资产保存失败");
            return asset;
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new IllegalArgumentException("读取或校验认证页资产失败", exception);
        }
    }

    /**
     * 要求归属。
     *
     * @param tenant 租户参数
     * @param id     主键ID
     * @param type   类型参数
     */
    public void requireOwned(String tenant, long id, String type) {
        TenantAuthPageAsset asset = repository.getById(id);
        if (asset == null || !tenant.equals(asset.getTenantId()) || !type.equals(asset.getAssetType())) {
            throw new IllegalArgumentException("资产不存在、类型不符或不属于当前租户");
        }
        requireIntegrity(asset);
    }

    /**
     * 公开资源。
     *
     * @param id 主键ID
     * @return 分页结果
     */
    public TenantAuthPageAsset publicAsset(long id) {
        TenantAuthPageAsset asset = repository.getById(id);
        if (asset == null) throw new IllegalArgumentException("资产不存在");
        requireIntegrity(asset);
        return asset;
    }

    private void requireIntegrity(TenantAuthPageAsset asset) {
        byte[] content = asset.getContent();
        if (content == null || asset.getContentLength() == null || content.length != asset.getContentLength()
                || asset.getSha256() == null || !asset.getSha256().equals(hex(sha256(content)))
                || !allowedMime(asset.getMimeType()) || !magic(content, asset.getMimeType())) {
            throw new IllegalStateException("认证页资产完整性校验失败");
        }
    }
}
