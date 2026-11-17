# 密钥挂载切换执行单（dev 环境，2026-10-30）

按[镜像密钥挂载契约](security-image-mount-contract.md)与[security-materials-runbook](security-materials-runbook.md)对 dev 环境执行密钥挂载标准化。test/prod 复用本清单，替换 `<环境>` 参数；生产执行前另按仓库约定补发布单。

## 0. 前置条件（任一不满足即暂停）

| # | 条件 | 核对方式 |
| --- | --- | --- |
| 1 | 镜像已按契约 §2 重建（应用 UID 10001、home 目录存在且属主正确、目录骨架、`APOLLO_SECURITY_KEY_DIR` 内置默认值） | 契约 §2 三条容器内验收命令 |
| 2 | dev 集群 kubectl context 可用 | `kubectl config get-contexts` |
| 3 | 材料源目录就绪且通过校验 | `python3 scripts/security/security-materials.py validate --root <受控材料目录>` |

> 旧镜像（无契约不变量）时 initContainer 复制仍可满足属主/权限，但 `HOME_OWNER_UNRESOLVABLE` 取决于镜像内 `user.home`；未确认前不要推进。

本清单中 `<context>`、`<deployment 名称>`、`<受控材料目录>`、`<镜像:tag>` 为占位符，按 dev 实际值填写；除占位符外不得改动 YAML 结构。

## 1. 创建 Kubernetes Secret（不可变）

```bash
python3 scripts/security/security-materials.py k8s \
  --root <受控材料目录> --context <context> --namespace apollo-dev --name apollo-security-dev-v1
# 核对 PLAN 输出后追加 --execute 执行
```

Secret 含七个 `.key` 与一个 `.bin`，创建后不可修改；轮换需新建 `apollo-security-dev-v2` 并滚动切换。

## 2. Deployment 增量

合并以下片段到 dev 的授权服务器 Deployment（`spec.template.spec`），保留既有容器参数；完整说明与字段语义见 runbook「Kubernetes」节。**镜像按契约重建后，`APOLLO_SECURITY_KEY_DIR` env 不再需要声明**；显式声明同值亦兼容。

```yaml
securityContext:
  runAsUser: 10001
  runAsGroup: 10001
  fsGroup: 10001
initContainers:
  - name: prepare-security
    image: busybox:1.36.1 # 使用内部批准的固定镜像/digest
    command:
      - sh
      - -ec
      - |
        umask 077
        mkdir -p /prepared/keyring /prepared/protection
        chmod 700 /prepared/keyring /prepared/protection
        for key in verification bff-context audit-ref social-subject social-secret smtp-password oss-sealing; do
          cat "/source/$key-v1.key" > "/prepared/keyring/$key-v1.key"
          chmod 600 "/prepared/keyring/$key-v1.key"
        done
        cat /source/unwrapping-key-v1.bin > /prepared/protection/unwrapping-key-v1.bin
        chmod 600 /prepared/protection/unwrapping-key-v1.bin
    volumeMounts:
      - name: source-security
        mountPath: /source
        readOnly: true
      - name: prepared-security
        mountPath: /prepared
containers:
  - name: center # 按实际容器名
    volumeMounts:
      - name: prepared-security
        mountPath: /run/apollo-security
        readOnly: true
volumes:
  - name: source-security
    secret:
      secretName: apollo-security-dev-v1
      defaultMode: 0440
  - name: prepared-security
    emptyDir:
      medium: Memory
```

## 3. Nacos 配置差异（dataId `apollo-user-iam.yaml`，dev 命名空间 `998b79c4-8597-47ac-851b-b459f2428ad6`）

| 配置项 | 切换后值 | 说明 |
| --- | --- | --- |
| `spark.iam.security.keyring.keys.*.material-ref`（7 项） | `file:${APOLLO_SECURITY_KEY_DIR}/keyring/<purpose>-v1.key` | purpose 与文件名对照见 rollout 文档「统一密钥根目录变量」；**先在 Deployment env / Nacos 删除七个 `APOLLO_*_KEY` 明文变量注入**，避免双源 |
| `spark.iam.security.keyring.validate-on-startup` | `true` | 容器环境建议开启；启动期急切加载，**改动需重启生效** |
| `protection.nacos-key-provider.unwrapping-key-file` | `file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1.bin` | bin 名按 dev 材料实际（历史为 `unwrapping-key-v1-dev.bin`，交付时归一） |
| `protection.sdk.application.signing.private-key-file` | `file:${APOLLO_SECURITY_KEY_DIR}/protection/apollo-protection-signing.key` | 与现有值仅路径部分变化，key-id 不动 |

切换后旧形态（`env:` 引用或绝对路径）从配置中移除，不允许两套并存；改动随 Pod 重建生效，运行期改 Nacos 不影响已加载材料。

## 4. 验收

```bash
# 材料：八个文件齐全、无软链、属主 10001、权限 0600
kubectl -n apollo-dev exec <pod> -- ls -la /run/apollo-security/keyring /run/apollo-security/protection
kubectl -n apollo-dev exec <pod> -- find /run/apollo-security -type l
# 启动日志：无 "Security key material source rejected"，validate-on-startup 通过
kubectl -n apollo-dev logs <pod> | grep -E "Security key material|Started IamServerApplication"
```

登录、Consent、token 签发与内省回归通过后，dev 验收完成；结果回填 deploy README 环境状态表。

## 5. 回滚

按依赖逆序：Nacos 切回原值 → Deployment 摘除 initContainer/挂载/volume → 重启。前置确认：原 `env:` 形态依赖的七个 `APOLLO_*_KEY` 环境变量若已从 Deployment 删除，回滚需先恢复注入。Secret 不可变，回滚不删除已创建对象。
