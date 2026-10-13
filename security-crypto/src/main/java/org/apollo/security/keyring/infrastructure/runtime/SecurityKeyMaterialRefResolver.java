package org.apollo.security.keyring.infrastructure.runtime;

import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.function.Function;
import org.apollo.security.keyring.api.SecurityKeyException;
import org.springframework.core.env.Environment;

/**
 * 安全键材料Ref解析器。
 *
 * @author zhouxinlei
 * @see org.apollo.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyMaterialRefResolver {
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
            throw new SecurityKeyException(SecurityKeyException.Code.SOURCE_UNAVAILABLE);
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
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
        }
        Path current = path.getRoot();
        for (Path part : path) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) {
                throw new SecurityKeyException(SecurityKeyException.Code.SOURCE_UNAVAILABLE);
            }
        }
        PosixFileAttributes before =
                Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile()
                || before.size() > 128
                || before.size() < 1
                || !before.owner()
                .equals(Files.getOwner(Paths.get(System.getProperty("user.home"))))
                || !Collections.singleton(PosixFilePermission.OWNER_READ)
                .containsAll(before.permissions())
                && !EnumSet.of(
                        PosixFilePermission.OWNER_READ,
                        PosixFilePermission.OWNER_WRITE)
                .containsAll(before.permissions())) {
            throw new SecurityKeyException(SecurityKeyException.Code.SOURCE_UNAVAILABLE);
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
            throw new SecurityKeyException(SecurityKeyException.Code.SOURCE_UNAVAILABLE);
        }
        return new String(bytes.array(), 0, bytes.position(), StandardCharsets.US_ASCII)
                .replaceFirst("\\r?\\n$", "");
    }
}
