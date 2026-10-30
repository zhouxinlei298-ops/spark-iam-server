# 临时随 JAR 打包密钥

> **状态：已废弃（2026-10-30 确认失效）。** POM 中的 `secret/` 资源块已移除，仓库根目录 `secret/`
> 已不存在，本文描述的构建与运行方式不再可用。新部署一律使用
> [镜像密钥挂载契约](security-image-mount-contract.md) 与
> [security-materials-runbook.md](security-materials-runbook.md) 的挂载形态；本文仅作历史参考保留。

当前镜像由外部平台使用 authorization-server 的 JAR 构建。无需修改 Dockerfile：Maven 将仓库根目录 secret/ 中的签名私钥和匹配的 KEK 文件原样复制到 JAR 的 BOOT-INF/classes/secret/。

构建前需要提供 secret/apollo-protection-signing.key 和 secret/unwrapping-key-v1-dev.bin、secret/unwrapping-key-v1-test.bin；后者是原始 KEK 字节，禁止文本过滤或 Base64 转换。密钥内容不要写入日志或文档。

先构建并安装支持 classpath 读取的 apollo-data-protection 依赖，再构建服务（Java 8）：

```bash
# 在 apollo-data-protection 仓库执行
mvn -pl apollo-data-protection-embedded -am install

# 在 apollo-user-center 仓库执行
mvn -pl authorization-server -am package -DskipTests
```

跨机器的流水线必须使用包含本次读取器改动的依赖制品；仅修改 authorization-server 的资源配置不足以支持 classpath。

本地 IDE 和容器运行环境变量均设置为：

```text
APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=classpath:secret/apollo-protection-signing.key
APOLLO_UNWRAPPING_KEY_FILE=classpath:secret/unwrapping-key-v1-dev.bin
```

本地 IDE 首次启动前执行 Maven resources:resources，或运行 Maven 构建，使资源进入 target/classes。环境变量仍由现有配置中心配置映射到签名私钥路径和 unwrapping-key-file 属性；本说明不修改配置中心。

验证 JAR 条目（仅查看文件名）：

```bash
jar tf authorization-server/target/apollo-user-center.jar | rg 'BOOT-INF/classes/secret/'
```

密钥会包含在 JAR 和容器镜像中，轮换需要重新构建发布。后续改为平台 Secret 挂载时，先将两个环境变量切换到挂载文件的绝对路径，再删除 POM 中 secret 资源块并重新构建镜像。磁盘路径读取保持支持；不要调用 getFile() 读取 JAR 内资源。

测试环境将 `APOLLO_UNWRAPPING_KEY_FILE` 设置为 `classpath:secret/unwrapping-key-v1-test.bin`。Maven 使用 `unwrapping-key-v*-*.bin` 匹配 secret 目录中的版本与环境密钥，按原始字节复制到 `secret/`；若两个文件都存在，两者都会进入 JAR，运行时按配置的精确文件名读取。
