# SparkIAM 本地文件密钥配置

> 文档有效性（2026-10-19）：有效操作参考；参数和环境前提在执行前逐项核对。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

本地开发使用固定 issuer `http://localhost:8701`，只用于本机 HTTP 回归，不得用于预发或生产。

## 密钥文件位置

默认位置为：

```text
~/.apollo/iam/authorization-server.local.jwks
```

也可通过 `OAUTH_SERVER_JWK_SET_FILE` 指向其他绝对路径。该文件必须是含私钥参数的 JWK Set，第一把 key 是活动 RSA `RS256` 签名私钥；不要复制仓库中的旧 JAP `jwks.json`，它应视为已泄露。

密钥文件只保存在开发者机器并设置为仅当前用户可读，例如：

```bash
mkdir -p ~/.apollo/iam
chmod 700 ~/.apollo ~/.apollo/iam
chmod 400 ~/.apollo/iam/authorization-server.local.jwks
```

不要把该文件放入 `authorization-server/src/main/resources`、项目目录、Nacos、Git 或环境变量。

## 当前开关状态

`bootstrap-local.yml` 保持：

```yaml
spark-iam:
  enabled: true
```

JAP Controller 已移除，`/oauth/authorize` 与 `/oauth/token` 由 SparkIAM Servlet Filter 提供。本地 profile 启动时必须提供上述 JWK 文件；缺失时应 fail-fast，不能生成临时密钥或回退到 classpath 私钥。

本地启动时使用：

```bash
cd authorization-server
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn spring-boot:run -Dspring-boot.run.profiles=local
```

缺少 JWK 文件会 fail-fast；这比生成临时密钥或回退到 classpath 私钥更安全。
