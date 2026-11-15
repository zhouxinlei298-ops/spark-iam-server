package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.function.Function;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

/**
 * 安全键材料Ref解析器。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyMaterialRefResolver {

    private static final Logger log = LoggerFactory.getLogger(SecurityKeyMaterialRefResolver.class);
    private final Environment environment;
    private final Function<String, String> env;

    /**
     * 创建配置或基础设施对象；只在受控边界保存所需依赖。
     *
     * @param environment 部署配置读取边界
     * @param env         环境变量值读取函数，禁止记录其返回值
     */
    public SecurityKeyMaterialRefResolver(Environment environment, Function<String, String> env) {
        this.environment = environment;
        this.env = env;
    }

    byte[] resolve(String ref) {
        if (ref == null) {
            throw new SecurityKeyException(SecurityKeyException.Code.MISSING);
        }
        String value;
        try {
            if (ref.startsWith("env:") && ref.substring(4).matches("[A-Za-z_][A-Za-z0-9_]*")) {
                value = env.apply(ref.substring(4));
            } else if (ref.startsWith("property:") && ref.substring(9).matches("[A-Za-z0-9._-]+")) {
                value = environment.getProperty(ref.substring(9));
            } else if (ref.startsWith("file:")) {
                value = readFile(Paths.get(ref.substring(5)));
            } else {
                throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
            }
        } catch (SecurityKeyException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable(
                    SecurityKeyException.Code.SOURCE_UNAVAILABLE,
                    "unexpected source failure (" + e.getClass().getSimpleName() + ")");
        }
        if (value == null || value.isEmpty()) {
            throw new SecurityKeyException(SecurityKeyException.Code.MISSING);
        }
        byte[] material;
        try {
            material = Base64.getDecoder().decode(value);
            if (!Base64.getEncoder().encodeToString(material).equals(value)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
        }
        if (material.length != 32) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_LENGTH);
        }
        return material;
    }

    private String readFile(Path path) throws Exception {
        if (!path.isAbsolute()) {
            throw new SecurityKeyException(
                    SecurityKeyException.Code.INVALID_FORMAT,
                    "file material-ref requires an absolute path: " + path);
        }
        Path current = path.getRoot();
        for (Path part : path) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) {
                throw unavailable(
                        SecurityKeyException.Code.SYMLINK_COMPONENT,
                        "symbolic link component rejected in material path: " + current);
            }
        }
        PosixFileAttributes before;
        try {
            before = Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException e) {
            throw unavailable(
                    SecurityKeyException.Code.SOURCE_ABSENT,
                    "material file is absent: " + path + " (check mount and APOLLO_SECURITY_KEY_DIR)");
        } catch (IOException e) {
            throw unavailable(
                    SecurityKeyException.Code.SOURCE_UNAVAILABLE,
                    "material attributes unreadable: " + path
                            + " (" + e.getClass().getSimpleName() + ")");
        }
        if (!before.isRegularFile()) {
            throw unavailable(
                    SecurityKeyException.Code.NOT_REGULAR_FILE,
                    "material is not a regular file: " + path);
        }
        if (before.size() < 1 || before.size() > 128) {
            throw unavailable(
                    SecurityKeyException.Code.SIZE_LIMIT,
                    "material file size out of range: " + path
                            + " (size=" + before.size() + ", expected 1..128)");
        }
        UserPrincipal homeOwner;
        try {
            homeOwner = Files.getOwner(Paths.get(System.getProperty("user.home")));
        } catch (Exception e) {
            throw unavailable(
                    SecurityKeyException.Code.HOME_OWNER_UNRESOLVABLE,
                    "owner of user.home cannot be resolved for owner comparison: "
                            + System.getProperty("user.home")
                            + " (" + e.getClass().getSimpleName() + ")");
        }
        if (!before.owner().equals(homeOwner)) {
            throw unavailable(
                    SecurityKeyException.Code.OWNER_MISMATCH,
                    "material owner must match user.home owner: " + path
                            + " (owner=" + before.owner().getName()
                            + ", user.home owner=" + homeOwner.getName() + ")");
        }
        boolean ownerOnly =
                Collections.singleton(PosixFilePermission.OWNER_READ)
                        .containsAll(before.permissions())
                || EnumSet.of(
                                PosixFilePermission.OWNER_READ,
                                PosixFilePermission.OWNER_WRITE)
                        .containsAll(before.permissions());
        if (!ownerOnly) {
            throw unavailable(
                    SecurityKeyException.Code.PERMISSION_TOO_OPEN,
                    "material file must be owner-only 0600/0400: " + path
                            + " (" + PosixFilePermissions.toString(before.permissions()) + ")");
        }
        ByteBuffer bytes = ByteBuffer.allocate(129);
        try (SeekableByteChannel channel =
                     Files.newByteChannel(
                             path,
                             new HashSet<OpenOption>(
                                     Arrays.asList(
                                             StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)))) {
            while (bytes.hasRemaining() && channel.read(bytes) != -1) {
            }
        }
        PosixFileAttributes after =
                Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (bytes.position() > 128
                || !Objects.equals(before.fileKey(), after.fileKey())
                || before.size() != after.size()
                || !before.permissions().equals(after.permissions())
                || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || !before.owner().equals(after.owner())) {
            throw unavailable(
                    SecurityKeyException.Code.UNSTABLE_SOURCE,
                    "material changed while being read: " + path
                            + " (changed=" + changedAttribute(before, after, bytes.position()) + ")");
        }
        return new String(bytes.array(), 0, bytes.position(), StandardCharsets.US_ASCII)
                .replaceFirst("\\r?\\n$", "");
    }

    private static String changedAttribute(
            PosixFileAttributes before, PosixFileAttributes after, int readBytes) {
        if (readBytes > 128) {
            return "size";
        }
        if (!Objects.equals(before.fileKey(), after.fileKey())) {
            return "identity";
        }
        if (before.size() != after.size()) {
            return "size";
        }
        if (!before.permissions().equals(after.permissions())) {
            return "permissions";
        }
        if (!before.lastModifiedTime().equals(after.lastModifiedTime())) {
            return "mtime";
        }
        if (!before.owner().equals(after.owner())) {
            return "owner";
        }
        return "unknown";
    }

    /**
     * 记录一次来源拒绝的运维诊断后返回异常；材料内容与来源值不进入日志或细节。
     *
     * @param code   文件来源细分错误分类
     * @param detail 只含路径、权限、属主等部署元数据的定位细节
     * @return 携带分类与细节的受控异常
     */
    private SecurityKeyException unavailable(SecurityKeyException.Code code, String detail) {
        log.warn("Security key material source rejected: {} ({})", code, detail);
        return new SecurityKeyException(code, detail);
    }
}
