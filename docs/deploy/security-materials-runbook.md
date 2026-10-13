# 密钥首次初始化与部署接入

七个 keyring 用途为独立 32 字节随机材料的标准 Base64 文本；解包 KEK 为 16 字节原始 SM4 二进制，文件后缀 `.bin`。脚本只依赖运维机器的 Python 3 标准库，不依赖 Maven、应用 JAR，也不在应用启动时生成材料。OAuth 签名材料不属于本脚本范围。

## 首次准备

从构建工作区单独交付 `scripts/security/security-materials.py` 到受控运维机器。脚本本身无密钥，可单独版本管理。既有环境禁止重新生成；只有首次初始化没有历史 wrappedDek/密文的新环境执行 init。以密钥管理用户运行，父目录预先准备且受控：

```bash
python3 security-materials.py init --root /opt/apollo/materials-v1
python3 security-materials.py validate --root /opt/apollo/materials-v1
```

init 仅接受不存在的根目录，不覆盖文件。七个用途禁止复用材料，所有文件 0600、目录 0700。生成后通过受控渠道备份。版本号 v1 对应 keyring active-version=1/read-versions=[1]；当前脚本是首次 v1 交付工具，不自动实施轮换。

开发/测试使用现有 security 目录。已有 KEK 文件名不同时显式提供，交付时归一为 unwrapping-key-v1.bin，字节不变：

```bash
python3 security-materials.py validate \
  --root /受控路径/security \
  --kek-file /受控路径/security/protection/unwrapping-key-v1-dev.bin
```

后续所有交付命令均可加同一个 --kek-file 参数。重新生成同名 KEK 无法解包旧 wrappedDek。脚本不输出密钥值，禁止 shell xtrace、Secret 内容导出、上传密钥到工单或提交仓库。

## Kubernetes

先验证来源并显示目标计划，再显式创建不可变 Secret。create 不覆盖已有对象，context 和 namespace 必填：

```bash
python3 security-materials.py k8s --root /opt/apollo/materials-v1 \
  --context dev-cluster --namespace apollo-dev --name apollo-security-v1
# 核对后执行同一命令，增加 --execute
python3 security-materials.py k8s --root /opt/apollo/materials-v1 \
  --context dev-cluster --namespace apollo-dev --name apollo-security-v1 --execute
```

Secret 包含七个 .key 和一个 .bin，应用仅引用文件。Kubernetes Secret 源卷使用符号链接，不能直接交给严格 keyring 读取器；initContainer 复制到内存 emptyDir。将以下片段合并到 Deployment 的 spec.template.spec，保留既有容器参数；UID/GID 和镜像按实际环境调整。应用镜像的 Java user.home 目录必须属于应用 UID，因当前读取器比较文件与 home 目录所有者。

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
  - name: center
    image: your-registry/apollo-user-center:your-version
    env:
      - name: APOLLO_SECURITY_KEY_DIR
        value: /run/apollo-security
    volumeMounts:
      - name: prepared-security
        mountPath: /run/apollo-security
        readOnly: true
volumes:
  - name: source-security
    secret:
      secretName: apollo-security-v1
      defaultMode: 0440
  - name: prepared-security
    emptyDir:
      medium: Memory
```

脚本在内存中构造 Secret 提交内容，不写包含材料的 YAML 文件、不打印 kubectl 输出。集群需按既有要求提供 Secret RBAC 和静态加密。Secret 更新不自动刷新内存副本或 registry；轮换应按新版本材料、读取版本及滚动部署方案单独执行。

## Docker Swarm

指定指向 Swarm manager 的 Docker context。脚本预检八个目标名称，逐个创建，不覆盖。Swarm 没有跨八个 Secret 的原子事务；中途失败保留已创建对象，核对元数据后继续处置，不删除材料重新生成：

```bash
python3 security-materials.py docker --root /opt/apollo/materials-v1 \
  --context dev-swarm --name apollo-dev-r1
python3 security-materials.py docker --root /opt/apollo/materials-v1 \
  --context dev-swarm --name apollo-dev-r1 --execute
```

创建名称为 `apollo-dev-r1-verification-v1` 等，解包名称为 `apollo-dev-r1-unwrapping-key-v1`。完整八文件模板见 [security-swarm.example.yml](security-swarm.example.yml)。Stack 对每个材料登记 external Secret，并使用相应 target；示例展示两个条目，其余六个 keyring 文件按同一模式添加：

```yaml
services:
  center:
    image: your-registry/apollo-user-center:your-version
    user: "10001:10001"
    environment:
      APOLLO_SECURITY_KEY_DIR: /run/secrets
    secrets:
      - source: verification
        target: /run/secrets/keyring/verification-v1.key
        uid: "10001"
        gid: "10001"
        mode: 0400
      - source: unwrapping
        target: /run/secrets/protection/unwrapping-key-v1.bin
        uid: "10001"
        gid: "10001"
        mode: 0400
secrets:
  verification:
    external: true
    name: apollo-dev-r1-verification-v1
  unwrapping:
    external: true
    name: apollo-dev-r1-unwrapping-key-v1
```

普通 Docker Compose 没有 Swarm Secret 管理能力；采用受控宿主机目录只读 bind mount，不假定文件型 secrets 的 uid/gid/mode 会生效。宿主机文件 UID 应与容器应用 UID 对应。

## 无容器

以应用运行用户准备新目录。先计划，再复制，目标必须不存在：

```bash
python3 security-materials.py bare --root /受控来源/materials-v1 \
  --destination /opt/apollo/security-v1
python3 security-materials.py bare --root /受控来源/materials-v1 \
  --destination /opt/apollo/security-v1 --execute
```

来源文件也须属于当前用户。跨用户交付通过既有受控渠道完成，不放宽来源权限。systemd 在已有 Service 段设置：

```ini
[Service]
Environment=APOLLO_SECURITY_KEY_DIR=/opt/apollo/security-v1
```

## Nacos 与启动验收

local/dev/test 的 bootstrap 不重复登记。合并到对应环境 Nacos 的现有节点中，七个 keyring 的 material-ref 使用以下路径，保持已有 keyId/purpose/active-version/read-versions 契约：

```yaml
apollo:
  security:
    keyring:
      validate-on-startup: true
      keys:
        oss-sealing:
          purpose: OSS_CREDENTIAL_SEALING
          active-version: 1
          read-versions: [1]
          material-ref: file:${APOLLO_SECURITY_KEY_DIR}/keyring/oss-sealing-v1.key
protection:
  nacos-key-provider:
    unwrapping-key-file: file:${APOLLO_SECURITY_KEY_DIR}/protection/unwrapping-key-v1.bin
```

其余六个用途文件见脚本 KEYS 列表及原部署说明。根目录变量只保存绝对目录，不带 file:。所有同环境实例及 BFF 两端保持相同用途/version 材料。启动验证包括文件格式、owner-only 权限、无符号链接、最终 Nacos 来源、keyring 启动校验和实际解包；禁止打印 Environment 或 Secret 内容。真实 Docker/Kubernetes 挂载与业务验收需在目标环境执行，脚本成功不等于应用生效。
