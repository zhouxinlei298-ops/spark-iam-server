package com.github.sparkzxl.security.keyring.infrastructure.keygen;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;

/**
 * 安全键Generator。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyGenerator {
    private SecurityKeyGenerator() {
    }

    /**
     * 独立显式命令入口；不得由普通应用启动或测试自动调用。
     *
     * @param arguments 显式命令参数，禁止包含数据库密码或材料值
     */
    public static void main(String[] arguments) throws Exception {
        if (arguments.length != 2 && arguments.length != 4 || !"--purpose".equals(arguments[0])) {
            throw new IllegalArgumentException(
                    "Usage: --purpose PURPOSE [--output /absolute/new/file]");
        }
        SecurityKeyPurpose.valueOf(arguments[1]);
        byte[] material = new byte[32];
        new SecureRandom().nextBytes(material);
        byte[] encoded =
                (Base64.getEncoder().encodeToString(material) + "\n")
                        .getBytes(StandardCharsets.US_ASCII);
        System.err.println("Save in deployment secret storage. Never commit generated material.");
        if (arguments.length == 2) {
            System.out.write(encoded);
        } else {
            Path path = Paths.get(arguments[3]);
            if (!"--output".equals(arguments[2]) || !path.isAbsolute()) {
                throw new IllegalArgumentException("Invalid output path");
            }
            Path current = path.getRoot();
            for (Path part : path) {
                current = current.resolve(part);
                if (Files.isSymbolicLink(current)) {
                    throw new IllegalArgumentException("Symbolic output path denied");
                }
            }
            Files.createFile(
                    path,
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rw-------")));
            Files.write(path, encoded, StandardOpenOption.WRITE);
        }
        java.util.Arrays.fill(material, (byte) 0);
        java.util.Arrays.fill(encoded, (byte) 0);
    }
}
