# Maven 私服换址实施计划：t.cngongbao.com:10003 → nexus.xianeyun.com:8081

- 编号：pending **0005**
- 日期：2026-11-23
- 状态：**实施计划已定稿待执行；切换依据与修改面已全部实证（§1/§2），pom 零改动（红线）**
- 上游依据：[057 fastjson → Jackson 迁移方案](../057-fastjson-to-jackson-migration-plan-20261114.md) §11.5 与 Maven 私服换址统一方案（2026-10-31 定稿）——settings.xml 是私服地址唯一来源，pom 不声明仓库地址
- 凭据：新 Nexus 账号/密码由用户提供（发版物料，**不入库不落文档**）；旧 Nexus 凭据在现有 settings 内

## 1. 背景与已实证事实（2026-11-16/23 核查）

1. **settings.xml 唯一地址源设计已生效**：全工作区 pom 零仓库声明（spark / work-framework / work-apollo / work-localization / personal / references 六类终验零残留）——本次换址 **pom 零改动**；任何 pom 出现私服地址即违反统一收口红线。
2. 地址只存在于 settings 的 **2 处**：①`<mirrors>` 私服 mirror 的 url 字面量（指向 maven-public 聚合仓）②`<profiles>` 的 `<nexus.base>` 属性（alt* 发布地址与 profile 内种子仓库链式引用）。
3. 认证机制：mirror `*,!central` 拦截的下载用 **mirror 同名 server** 认证；deploy 用 `altReleaseDeploymentRepository` / `altSnapshotDeploymentRepository` 属性中的 id（hznexus-releases / hznexus-snapshots）对应 server——**server id 是锚点，换凭据勿改 id**。
4. 本机实际生效源为 `/usr/local/maven/conf/settings.xml`（Maven 3.9.11 全局 conf，`~/.m2` 下无 settings）；分发模板为 `/Users/zhouxinlei/Desktop/settings.xml`（2026-11-16 已修正 servers 段）。
5. **新 Nexus 拒绝匿名读（maven-public 实测 401）**——一切仓内/仓外 settings 必须带凭据段。
6. 旧 Nexus 的 spark-signature `1.0.0-SNAPSHOT` 构建（2026-10-21/22 的 -1/-2）已被用户删除——依赖它的构建（apollo-report-server 消费 `spark-signature.version=1.0.0-SNAPSHOT`）在旧地址已会失败，与新 Nexus 切换互不影响、按 §3 统一补发。

## 2. 修改面全景（已实证清单）

### 2.1 settings 文件（3 份，每份同样 3 类改动）

| 文件 | 角色 |
| --- | --- |
| `/usr/local/maven/conf/settings.xml` | 本机实际生效源（含 4 个 server：maven-releases / maven-snapshots / hznexus-releases / hznexus-snapshots） |
| `/Users/zhouxinlei/Desktop/settings.xml` | 团队分发模板（2026-11-16 已修正 servers 段，结构同上） |
| settings-local.xml | 若存在于桌面/其他位置则一并同步（先定位） |

每份文件的改动：
- mirror url：`http://t.cngongbao.com:10003/repository/maven-public/` → 新 Nexus maven-public 路径
- `nexus.base`：`http://t.cngongbao.com:10003` → `http://nexus.xianeyun.com:8081`（协议先实测，见 §4-D2）
- 4 个 server 凭据统一换为用户提供凭据（**server id 不变**——id 是 mirror 认证与 alt* 发布的锚点）
- useInsecureHttp 块按协议实测定（http → 保留/补齐；https 自签证书 → 另配信任）

### 2.2 仓内 settings.xml ×12 仓（运维打包 CI 用，**裁决：统一切 master 分支**）

形态统一：`mirrorOf=*` 全拦 + 3 个 URL（mirror / repositories / pluginRepositories）+ 无凭据段。全量 fetch + 全分支历史扫描实证（2026-11-23）：

| 仓 | master 含 settings.xml | 其他分支含（本次不动，运维打包自理） |
| --- | --- | --- |
| apollo-user-center | ✓ | master-localization-platform、hotfix-20261112 |
| apollo-iam-server | ✗（master 无） | feat-v1.1、master-localization-platform |
| apollo-auth | ✓ | feat-basic-1.16.15、master-localization-platform |
| apollo-dataflow | ✓ | feat-basic-1.16.15、master-localization、release-20261118、test |
| apollo-file | ✓（master） | feat-basic-1.16.15、master-localization(-binjiang)、patch-1/2、test |
| apollo-gateway | ✓（master） | feat-basic-1.16.15、master-localization(-binjiang) |
| apollo-platform | ✓ | dev、feat-middleware-upgrade、feat-v1.0/v1.1、master-localization-platform、release-20261115 |
| apollo-pr | ✓（master） | feat-basic-1.16.15、master-localization |
| apollo-purchase | ✓（master） | feat-basic-1.16.15、master-localization(-binjiang)、release-20261118、test |
| apollo-quota | ✓ | feat-basic-1.16.15、master-localization(-binjiang/platform)、release-20261118 |
| apollo-report | ✓（master） | feat-basic-1.16.15 |
| apollo-workflow | ✓（master） | feat-basic-1.16.15、master-localization(-binjiang) |

改动（仅 master 分支，每文件）：3 个 URL 替换为 `http://nexus.xianeyun.com:8081/repository/maven-public`；**必须补 servers 段**（`id=nexus`，与极简版 mirror 同 id 天然匹配认证；凭据同 §2.1）——新 Nexus 匿名 401 实测，只改 URL 会直接失败。

不纳入：apollo-user-web（停更）、expert 三子仓（无 settings.xml）、mysql2kingbase / backstage-management（无 Maven 构建）、spark 侧其余仓（实测仅 spark-iam-server 有仓内 settings.xml，已含于上表）。

### 2.3 第一方制品重发（新 Nexus 无第一方构件，deploy 通道与旧一致）

| 制品 | 版本 | 来源仓（release-20261115/master） |
| --- | --- | --- |
| sparkzxl-framework | 2.0.1-SNAPSHOT | sparkzxl-framework（含 seata 2.5.0/nacos 2.5.4 合并 + fastjson 终态 + nexus-staging 废弃 `7f9830c7`） |
| phoenix-framework | 1.0.6-SNAPSHOT | phoenix-framework |
| spark-iam | 0.1.0-SNAPSHOT | spark-iam |
| spark-data-protection | 1.0-SNAPSHOT | spark-data-protection |
| spark-iam-server（含 integrations administration-sdk 全模块） | 1.0.0-SNAPSHOT | spark-iam-server |
| **spark-signature 全 7 模块** | **1.0.0-SNAPSHOT**（现行流转版本，非 1.0.0 release） | spark-signature |

注意：spark-signature 现行流转版本为 **1.0.0-SNAPSHOT**（apollo-report-server 等消费），重发必须走 snapshots 仓；deploy 前置推送：sparkzxl-framework 未推提交 `237f8904`（bean validation 修复）、phoenix-framework `feat-middleware-upgrade` 领先 origin/master 7 提交（seata 线）。

### 2.4 第三方私有 jar 推送（中央仓无、新 Nexus 命中 0，运维不迁移）

| 构件 | GAV | 引用面 |
| --- | --- | --- |
| dbwrap4j | `com.olym.smw:dbwrap4j:3.1.0` | apollo-report-server |
| kingbase8 | `cn.com.kingbase:kingbase8:8.6.0` | 金仓线 4 处 |
| tongweb-spring-boot-starter-2.x | `com.tongweb.springboot:…:7.0.E.6_P2` | 18 处 |
| tongweb-spring-boot-websocket-2.x | 同 groupId | 7 处 |
| tongweb-spring-boot-reactor-starter | `com.tongweb:tongweb-spring-boot-reactor-starter` | 2 处 |

本地仓库三目录树（com/olym、cn/com/kingbase、com/tongweb）全量 jar 完整性已验证；**tongweb 推送范围已定案（2026-11-23 与安装包介质比对）：本地仓库 com/tongweb 下 11 个构件全量推送（starter-2.x / websocket-2.x / reactor-starter / reactor-tongweb-core / reactor-tongweb-http / embed-core / embed-el / embed-websocket / dependencies-check / javax-annotation 1.2 / lic-sdk 4.4.1.1，覆盖工作区 3 个直接引用及全部传递依赖）；安装介质 `work-localization/TongWebV7.0.E6/`（embed/reactor/transform/gmssl 四 zip）为备源登记，其中 data-jdbc/monitor/stand-starter/maven-plugin/jsp/HulkCP/gmssl/transform 等未被工作区引用，不推送**；执行方式为遍历目录树逐 GAV `mvn deploy:deploy-file`（repositoryId 指向新 Nexus releases 的 server id，jar+pomFile 成对）。推完反向核对：全工作区 pom 的 groupId 清单逐组在新 Nexus 命中。

## 3. 实施顺序（里程碑）

| 序 | 里程碑 | 内容 | 验证 |
| --- | --- | --- | --- |
| M0 | 前置确认 | 新 Nexus 仓库拓扑（REST `/service/rest/v1/repositories` 列实际仓库名，对齐 mirror/alt* 路径仓库名段）；协议实测（http/https）；**前置推送**：framework `237f8904` 与 phoenix feat-middleware-upgrade 7 提交 | REST 列表 + 推送成功 |
| M1 | settings 换址 | §2.1 三份文件：2 处地址 + 4 server 凭据 + useInsecureHttp 按协议；换址前备份（`settings.xml.bak-20261123`） | 任一仓 `mvn -U compile` 拉取成功（失败回滚备份可逆） |
| M2 | 第一方制品重发 | §2.3 六件按序：framework → spark-iam → data-protection → server → phoenix → spark-signature | 各仓 deploy BUILD SUCCESS + 新 Nexus metadata 时间戳为当天 |
| M3 | 第三方 jar 推送 | §2.4 三目录树全量 deploy-file + groupId 反向核对 | 全清单直查 200 |
| M4 | 仓内 settings.xml 换址 | §2.2 十二仓 master 分支：3 URL + 补 servers 段，逐仓提交推送（运维直接提交的文件，改后知会运维重新同步打包环境） | 任选 1 仓 `mvn -s settings.xml compile` 实测打包路径 |
| M5 | 消费方全量验证 | work-apollo 四消费仓 `mvn -U compile`；三仓 fastjson 回归（server / data-protection / iam-server mvn test） | 全绿 |

## 4. 决策点

| # | 决策点 | 默认 |
| --- | --- | --- |
| D1 | 构件迁移范围：新 Nexus 只承载当前基线版本（§2.3/§2.4 重发），历史版本构件不迁移 | 默认如此；如运维有全量迁移计划则 §2.3/§2.4 推送可省 |
| D2 | 新地址协议 | 实测定（8081 端口 http/https 待探）；http → useInsecureHttp 放行；https 自签 → 另配信任 |
| D3 | npm `.npmrc`（local-npm 仓）是否同步切换 | 独立关联项，不在本计划，单独确认 |
| D4 | 部署线分支（master-localization* 等）的仓内 settings.xml | 本次不动（裁决：统一切 master），运维打包切换日自行处理 |

## 5. 影响面与回滚

- **pom 零改动**（红线；终验零残留）；spark-user-web 等前端无涉
- apollo-iam-server / apollo-platform 消费 administration-sdk 走 M2 重发的新快照，版本声明 1.0.0-SNAPSHOT 零改动
- 回滚：M1 备份文件改回旧地址即恢复旧私服（构件双仓并存期互不影响）；M2-M4 制品为新 Nexus 单向新增，无回滚需求
- 换址切换窗口与 CI 打包高峰错开：切换瞬间的打包可能混合新旧私服拉取，失败重试即可

## 6. 工作量

约 **0.5~1 人日**（settings×3 + 制品重发×6 + jar 推送×1 目录树 + 仓内 settings×12 仓脚本化 + 验证）。

## 7. 实施记录

| 日期 | 里程碑 | 提交/验证 | 备注 |
| --- | --- | --- | --- |
| — | — | — | — |
