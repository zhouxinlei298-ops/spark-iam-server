# 镜像密钥挂载契约（K8s / Docker）

适用对象：`spark-iam-server`（authorization-server 可执行镜像）。镜像由外部平台构建，本文件规定镜像**必须预置**的目录、属主与环境变量默认值，以及 K8s/Docker 侧的标准挂载形态。目标：Secret 挂载不再需要在 Nacos 逐环境改路径、不再出现"挂了读不到"的启动失败。

配套文档：材料初始化与交付见 [security-materials-runbook.md](security-materials-runbook.md)；材料路径统一根变量见 [security-crypto-rollout-20261007.md](security-crypto-rollout-20261007.md)「统一密钥根目录变量」。

## 1. 密钥材料清单与唯一约定路径

所有材料统一挂在根目录 `${APOLLO_SECURITY_KEY_DIR}` 下（本契约默认 `/run/apollo-security`）：

| # | 材料 | 约定路径 | 格式 |
| --- | --- | --- | --- |
| 1–7 | 七个 keyring 材料 | `${APOLLO_SECURITY_KEY_DIR}/keyring/<purpose>-v1.key`（verification / bff-context / audit-ref / social-subject / social-secret / smtp-password / oss-sealing） | 32 字节随机材料的标准 Base64 文本 |
| 8 | Data Protection SM4 解包 KEK | `${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1.bin` | 16 字节原始二进制，禁止 Base64 |
| 附 | DP SM2 请求签名私钥 | `${APOLLO_SECURITY_KEY_DIR}/protection/apollo-protection-signing.key` | 单行 Base64(PKCS#8 DER) |
| 预留 | 签名 JWK Set / 托管签名材料 | `${APOLLO_SECURITY_KEY_DIR}/signing/`（`jwk-set.json`、`managed/`） | 按签名模式，见 rollout 文档 |

KMS 演进说明：`material-ref` 的 `property:` 前缀走 Spring Environment，未来接 KMS 下发配置源时无需改代码；当前不预建 `kms:` 扩展。`.bin` 的 NacosKeyProvider 本身已是「本地 KEK + Nacos wrappedDek」信封结构，KMS 化属 apollo-data-protection 仓库改造。

## 2. 镜像构建契约（平台的验收标准）

镜像必须满足三个不变量，缺一即视为镜像不合格：

1. **应用用户 home 目录存在且归应用 UID 所有。** keyring 读取器会比较材料文件属主与 `user.home` 属主（`SecurityKeyMaterialRefResolver` 的 `OWNER_MISMATCH` 检查）；极简镜像没有 home 目录时属主解析直接失败（`HOME_OWNER_UNRESOLVABLE`），这是最隐蔽的启动失败源。
2. **预建密钥目录骨架** `${APOLLO_SECURITY_KEY_DIR}` 及其下 `keyring/`、`protection/`、`signing/`，属主为应用 UID、目录模式 0700。挂载卷会遮盖目录内容，但骨架保证未挂载时得到明确的 `SOURCE_ABSENT` 而不是目录不存在，并固定挂载点路径。
3. **内置环境变量默认值** `ENV APOLLO_SECURITY_KEY_DIR=/run/apollo-security`。应用 UID 与 runbook 保持一致的 10001；home 路径按平台镜像实际调整（示例 `/home/iam`）。

参考 Dockerfile 片段（参数按平台实际调整，不变量不变）：

```dockerfile
ENV APP_UID=10001 APP_GID=10001 APP_HOME=/home/iam
RUN groupadd -g ${APP_GID} iam \
    && useradd -u ${APP_UID} -g ${APP_GID} -d ${APP_HOME} -m iam \
    && mkdir -p /run/apollo-security/keyring /run/apollo-security/protection /run/apollo-security/signing \
    && chown -R ${APP_UID}:${APP_GID} /run/apollo-security \
    && chmod 700 /run/apollo-security /run/apollo-security/keyring /run/apollo-security/protection /run/apollo-security/signing
ENV APOLLO_SECURITY_KEY_DIR=/run/apollo-security
USER ${APP_UID}
```

镜像验收命令（容器内执行，三条都须满足）：

```bash
id          # 应用 UID/GID 为约定值
stat -c '%U %a' "$HOME" /run/apollo-security /run/apollo-security/keyring   # 属主为应用 UID，目录 700
echo "$APOLLO_SECURITY_KEY_DIR"   # /run/apollo-security
```

## 3. Kubernetes 形态（标准）

**不能把 Secret 卷直接挂到约定路径**：K8s Secret 卷由 `..data → ..2024_*` 软链链构成，文件属主为 root，defaultMode 0644（设 fsGroup 还会补组读位），分别触发读取器的 `SYMLINK_COMPONENT`、`OWNER_MISMATCH`、`PERMISSION_TOO_OPEN` 拒绝。这是安全设计的刻意行为，不要放宽读取器适配。

标准形态是 **initContainer 把 Secret 复制到内存 emptyDir**（属主/权限/无软链三关一次满足），完整 YAML 以 [security-materials-runbook.md](security-materials-runbook.md)「Kubernetes」一节为准。采用本契约镜像后的增量：

- Deployment 里不再需要声明 `APOLLO_SECURITY_KEY_DIR` env（镜像已内置）；显式声明同值亦兼容。
- initContainer 与应用容器共用 pod 级 `securityContext.runAsUser=10001`，复制出的文件属主天然匹配；`user.home` 不变量由镜像保证，部署侧无需处理。

## 4. Docker Swarm 形态

Swarm Secret target 是普通文件且支持 per-secret `uid/gid/mode`，可直挂、无需 initContainer：模板见 [security-swarm.example.yml](security-swarm.example.yml)（target `/run/secrets/keyring/*.key` 与 `/run/secrets/protection/unwrapping-key-v1.bin`，mode 0400，`APOLLO_SECURITY_KEY_DIR=/run/secrets`）。镜像 home 目录不变量仍必须满足。

## 5. Nacos 配置模板（容器环境统一写法）

七个 keyring `material-ref` 统一写 `file:${APOLLO_SECURITY_KEY_DIR}/keyring/<purpose>-v1.key`（完整 YAML 见 rollout 文档「统一密钥根目录变量」，此处不重复）；数据保护两项统一为：

```yaml
protection:
  nacos-key-provider:
    unwrapping-key-file: file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1.bin
  sdk:
    application:
      signing:
        private-key-file: file:${APOLLO_SECURITY_KEY_DIR}/protection/apollo-protection-signing.key
```

容器与 K8s 环境建议启用 `spark.iam.security.keyring.validate-on-startup: true`：启动期急切加载全部材料并 fail-fast，配合 2026-10-30 起的细分原因码，挂载问题在发布门禁阶段暴露而不是首次业务调用时。

## 6. 失败原因对照表（2026-10-30 细分原因码）

读取器拒绝材料来源时输出一条 WARN 日志：`Security key material source rejected: <CODE> (<detail>)`，`detail` 只含路径、权限、属主等部署元数据，不含材料内容；`validate-on-startup=true` 时启动异常信息携带同一 `detail`。OSS 凭据外部错误契约不受影响（细分分类仍归并 `CREDENTIAL_KEYRING_SOURCE_UNAVAILABLE`）。

| CODE | 根因 | 修复动作 |
| --- | --- | --- |
| `SOURCE_ABSENT` | 配置的 file: 路径不存在 | 核对挂载是否成功、`APOLLO_SECURITY_KEY_DIR` 与实际挂载点是否一致、文件名版本号 |
| `SYMLINK_COMPONENT` | 路径任一层级是符号链接（K8s Secret 直挂的典型命中） | 改用 initContainer 复制形态，或 Swarm per-secret 直挂 |
| `NOT_REGULAR_FILE` | 路径指向目录、设备等非普通文件 | 核对挂载路径写到文件级而不是目录级 |
| `SIZE_LIMIT` | 文件为空或超过 128 字节 | `.key` 必须是单行 Base64；`.bin` 必须是恰好 16 字节原始二进制，重新交付材料 |
| `OWNER_MISMATCH` | 材料属主 ≠ `user.home` 属主（直挂卷属主常为 root） | initContainer 以应用 UID 复制；或镜像/卷参数保证属主一致 |
| `HOME_OWNER_UNRESOLVABLE` | `user.home` 不存在或属主不可解析 | 镜像必须创建应用用户 home 目录并 chown（契约不变量 1） |
| `PERMISSION_TOO_OPEN` | 权限超出属主 0600/0400 | initContainer `umask 077` + `chmod 600`；Swarm secret `mode: 0400`；不要用会补组位的 fsGroup 直挂 |
| `UNSTABLE_SOURCE` | 读取前后属性比对发现材料被并发修改 | 排查是否有轮换/覆盖进程在运行期改写材料；轮换走滚动部署 |

## 7. 验收清单

镜像侧：§2 三条验收命令通过。
部署侧：pod 内 `ls -la /run/apollo-security/keyring` 八个材料齐全、无软链（`find /run/apollo-security -type l` 为空）、属主为应用 UID；以 `--spark.iam.security.keyring.validate-on-startup=true` 启动成功且日志无 `Security key material source rejected`。
材料侧：交付前在源目录跑 `python3 scripts/security/security-materials.py validate --root <受控目录>`。
