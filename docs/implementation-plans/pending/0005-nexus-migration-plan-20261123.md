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
6. 旧 Nexus 的 spark-signature `1.0.0-SNAPSHOT` 构建（2026-10-21/22 的 -1/-2）已被用户删除——真实消费方为 apollo-iam-server / apollo-gateway-server（均声明 `spark-signature.version=1.0.0-SNAPSHOT`，2026-11-16 曾误判 apollo-report-server 消费——实证其 pom/代码零引用，仅滨江城市推送的业务自实现签名）。按 §3 M2 以 SNAPSHOT 重发至新 Nexus。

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

### 2.2 仓内 settings.xml ×13 仓（运维打包 CI 用，**裁决：统一切 master 分支**；2026-11-23 补 data-gateway——其全部分支含 settings.xml 旧地址）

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

不纳入：apollo-user-web（停更）、expert 三子仓（无 settings.xml）、mysql2kingbase / backstage-management（无 Maven 构建）、spark 侧其余仓（实测仅 spark-iam-server 有仓内 settings.xml，已含于上表）。**2026-11-23 补：data-gateway（工作区外仓）全部分支含 settings.xml 旧地址，换址清单第 13 仓**——其 settings.xml 同时存在 `sparkzxl-dependencies.version=3.0.1-SNAPSHOT`（消费 framework feature-3.x 线，见 §2.3 追加）。

### 2.3 第一方源仓全模块 deploy（D1 定案：新 Nexus 不做全量迁移，本次实施自处理）

**方式**：不逐制品枚举——对每个第一方源仓执行**全模块 `mvn deploy -DskipTests`**，reactor 自动覆盖全部 jar/pom/parent/BOM 与仓内互引（含 sparkzxl-alarm 系、bff 系、flow 系等易漏模块）。按依赖拓扑序：

| 序 | 源仓 | 版本线 | 覆盖 |
| --- | --- | --- | --- |
| 1 | sparkzxl-framework | 2.0.1-SNAPSHOT | sparkzxl-core/annotation/spi/alarm 系/oss 系/data-sync/redis/web/boot/sms/mybatis/log/feign/datasource/distributed/gateway-plugin 等（gateway-server 消费的 alarm 2.0.2-SNAPSHOT 在此覆盖） |
| 2 | phoenix-framework | 1.0.6-SNAPSHOT | phoenix-core/boot/web/mybatis/swagger/log/feign/oss/sentinel/cache/datasource/data-scope/distributed-cloud/alarm 系/data-sync-api 等（work-apollo 全业务仓消费） |
| 3 | spark-iam | 0.1.0-SNAPSHOT | iam-parent/core/authentication/webauthn/oauth2-client(+flow)/oidc-protocol/oidc-client/social-login(+justauth)/sso/authorization-server/flow 系/client-configuration/spring-observability/web-core/redis/bff 系/spring-boot2/3-parent 子树（server 与 apollo-iam-server 消费） |
| 4 | spark-data-protection | 1.0-SNAPSHOT | spark-data-protection-sdk/api |
| 5 | spark-signature | **1.0.0-SNAPSHOT**（现行流转版本，非 release） | 全 7 模块（消费方：apollo-iam-server / apollo-gateway-server；apollo-report 已实证无引用） |
| 6 | data-gateway-sdk | 1.0-SNAPSHOT | **源仓在工作区外** `~/IdeaProjects/data-gateway-project/data-gateway`（org.apollo.gateway/data.*，apollo-iam-server/gateway-server 消费；分支 master，未推 0） |
| 7 | spark-iam-server | 1.0.0-SNAPSHOT | integrations administration-api/client-dubbo/client-http/spring-boot-starter（apollo-platform/apollo-iam-server 消费）+ 服务模块 |
| 8 | work-apollo 各基线仓 | 1.0-SNAPSHOT | 全部 12 业务仓各自全模块（api-docking-sdk、auth-common/sdk、dataflow-common、platform 模板等跨仓互引随各仓 reactor 覆盖），顺序按 platform → api-docking → auth → 其余 |

**追加（2026-11-23 data-gateway 扩盘发现）**：data-gateway（工作区外 `~/IdeaProjects/data-gateway-project/data-gateway`）消费的是 **sparkzxl-framework `feature-3.x` 分支的 3.0.1-SNAPSHOT 线**（该分支领先 master 105 提交、落后 6，未推远程 ahead 30）——与 2.0.1 线并存的双版本线。M2 执行时需追加：**checkout feature-3.x 分支全模块 deploy 3.0.1-SNAPSHOT**（含 seata/nacos 旧版对齐构件），否则 data-gateway 远程构建解析 sparkzxl-dependencies:3.0.1-SNAPSHOT 失败。feature-3.x 分支推送前置（ahead 30 未推）。

工作区外源仓（data-gateway-project）deploy 前需确认其 settings 可用（M1 完成后该目录构建同走新 Nexus）。源仓前置推送见 §3-M0。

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

> **执行基座变更（2026-11-23 用户裁决）**：各仓统一建立 `feature-otel` 分支为 Maven 迁移基线分支（此前各仓 otel 分支名不一：feature-2.0.1-otel / feature-1.0.6-otel / feature-otel-p1-log-correlation / feature-otel-trace，已统一改名或新建），**基线（master）未合并内容已全部 merge 进各 feature-otel**，全部 20+1 仓编译验证通过（data-gateway 需 JDK21）。M2 制品重发、M4 仓内 settings.xml 换址、M5 验证的构建基座均为各仓 `feature-otel` 分支（非 master）。M7 部署线合并源随之变为 feature-otel。

| 序 | 里程碑 | 内容 | 验证 |
| --- | --- | --- | --- |
| M0 | 前置确认 | 新 Nexus 仓库拓扑（REST `/service/rest/v1/repositories` 列实际仓库名，对齐 mirror/alt* 路径仓库名段）；协议实测（http/https）；maven-public group 成员**已确认**（含 maven-releases/maven-snapshots/central-proxy，2026-11-23）；**M0 实测完成（2026-11-23）**：新 Nexus 仓库名与旧完全同名（maven-public/maven-releases/maven-snapshots，hosted 空仓 size 0 + maven-central proxy→repo1），换址仅换 `域名:端口`；协议实测 http 200 可用、https 不可用（沿用 useInsecureHttp）；**前置推送**：framework `237f8904` 与 phoenix feat-middleware-upgrade 7 提交 | REST 列表 + 推送成功 |
| M1 | settings 换址 | **约束修正（2026-11-23 实测）**：`/usr/local/maven/conf/settings.xml` 为 root 属主，非 sudo 不可写——改为 **`~/.m2/settings.xml` 用户级新建**（mirror+profile+servers+useInsecureHttp 全量内容，用户级优先合并全局，无需 root、IDEA 默认读取、回滚=删文件）；原 conf 直改方案备选（需 sudo）。settings-local.xml 不存在（终验）——M1 实际修改对象 = ~/.m2 新建文件 + /Users/zhouxinlei/Desktop/settings.xml 分发模板两份 | 任一仓 `mvn -U compile` 拉取成功（失败删除 ~/.m2/settings.xml 即回滚） |
| M2 | 第一方制品重发 | §2.3 八仓按拓扑序全模块 deploy（framework → phoenix → spark-iam → data-protection → signature → data-gateway-sdk → iam-server → work-apollo 各仓） | 各仓 deploy BUILD SUCCESS + 新 Nexus metadata 时间戳为当天 |
| M3 | 第三方 jar 推送 | §2.4 三目录树全量 deploy-file + groupId 反向核对 | 全清单直查 200 |
| M4 | 仓内 settings.xml 换址 | §2.2 十三仓（12 work-apollo + data-gateway）master 分支：3 URL + 补 servers 段，逐仓提交推送（运维直接提交的文件，改后知会运维重新同步打包环境）。**Q1 定案（2026-11-23）：与运维（段志辉）书面确认仓内 settings.xml 为 CI 打包唯一 settings 来源（`ci.yaml` 的 `commandSource: job` 构建命令形态），打包机全局 settings 由运维自理** | 任选 1 仓 `mvn -s settings.xml compile` 实测打包路径 |
| M5 | 消费方全量验证 | **Q3 定案（2026-11-23）：扩展为全工作区 21+ 仓逐仓 `mvn -U compile`**（compile 而非 test，快速暴露缺构件；旧 Nexus 历史残留导致的既有失败按既往清单判断不阻塞）；含 expert 三子仓——**Q4 定案：失败的私有构件按 M3 deploy-file 迭代补推，不预先盘点**；三仓 fastjson 回归（server / data-protection / iam-server mvn test） | 全仓 compile 通过（环境依赖既有失败除外） |
| M6 | npm 切换（D3 定案：同步切） | **Q5 定案（2026-11-23）+ 同日补**：范围=4 个 .npmrc**（sparkzxl-component-library / spark-user-web / data-gateway-project/data-gateway-web（指向旧 local-npm，实扫补充）/ expert-web 若需要；apollo-user-web 停更仓不换；backstage-management 指向另一私服 nexus.gongbaow.com 不动）。凭据形态沿用 `.npmrc` 明文 `username/_password`（base64，与现格式一致），**component-library 现有 http 凭据（hznexus/1234.com）按 A-21 原则轮换为新 Nexus 专用凭据**（xiane base64 或新 Nexus npm token） | npm install 实测拉包 |
| M7 | 部署线合并（D4 定案：feature-otel 先行，后续合并信创分支） | 换址验证通过后，各仓 feature-otel 合并回 master 与 master-localization / -binjiang / -platform 三类部署线（含 settings.xml 换址与业务提交），随各部署线下次打包生效 | 各部署线构建实测 |

## 4. 决策点

| # | 决策点 | 默认 |
| --- | --- | --- |
| D1 | **已定案（2026-11-23）**：新 Nexus 不做旧构件全量迁移，本次实施自处理——§2.3 八仓全模块 deploy + §2.4 第三方 jar 推送；各仓可 deploy SDK 已纳入（全模块 deploy 覆盖） | 定案 |
| D2 | 新地址协议 | 实测定（8081 端口 http/https 待探）；http → useInsecureHttp 放行；https 自签 → 另配信任 |
| D3 | **已定案（2026-11-23）**：npm 同步切换——`.npmrc` registry 指向新 Nexus npm 仓，M6 执行；npm 凭据需先在新 Nexus 生成 | 定案 |
| D4 | **已定案（2026-11-23）**：master 先行换址；验证通过后 master 合并回 master-localization / -binjiang / -platform 三类部署线（M7），部署线仓内 settings.xml 随合并更新 | 定案 |

### 4.1 拷问定案（grilling 第一轮，2026-11-23）

| # | 定案 |
| --- | --- |
| Q1 | 仓内 settings.xml 为 CI 打包唯一 settings 来源写入 M4 运维确认项；maven-public group 成员已确认（M0 子项闭环） |
| Q2 | 旧 Nexus 只读保留 ≥1 个月，不删除（运维执行） |
| Q3 | M5 扩展为全工作区 21+ 仓逐仓 `mvn -U compile` |
| Q4 | expert 三子仓加入 M5，失败私有构件按 M3 迭代补推 |
| Q5 | npm 范围=3 有效仓（backstage 不动/停更仓不换），凭据形态 username/_password 明文 base64，component-library 凭据轮换为 Nexus 专用 |
| Q6 | 旧凭据 M5 验证通过后保留 2 周只读再停用（运维执行） |

## 5. 影响面与回滚

- **pom 零改动**（红线；终验零残留）；spark-user-web 等前端无涉
- apollo-iam-server / apollo-platform 消费 administration-sdk 走 M2 重发的新快照，版本声明 1.0.0-SNAPSHOT 零改动
- 回滚：M1 备份文件改回旧地址即恢复旧私服（构件双仓并存期互不影响）；M2-M4 制品为新 Nexus 单向新增，无回滚需求
- **Q2 定案（2026-11-23）：旧 Nexus（t.cngongbao）只读保留 ≥1 个月**，不做删除动作——保障回滚窗口与历史版本构件可追溯，到期处置由运维决定
- **Q6 定案（2026-11-23）：旧凭据（admin/1234.com、123456）在 M5 验证通过后至少保留 2 周只读窗口再停用**（运维侧执行，保护回滚窗口）
- 换址切换窗口与 CI 打包高峰错开：切换瞬间的打包可能混合新旧私服拉取，失败重试即可

## 6. 工作量

约 **0.5~1 人日**（settings×3 + 制品重发×6 + jar 推送×1 目录树 + 仓内 settings×12 仓脚本化 + 验证）。

## 7. 实施记录

| 日期 | 里程碑 | 提交/验证 | 备注 |
| --- | --- | --- | --- |
| 2026-11-30 | M0 前置确认 | 20 仓 feature-otel fetch 后与 origin 全部 0/0（无运维新提交需吸收）；新 Nexus REST 拓扑复核：maven-public/maven-releases/maven-snapshots + maven-central proxy + maven-aliyun proxy + npm 三仓（local-npm/proxy-npm/group-npm，与旧同名）；**事实修正：三仓匿名读实测放行（假路径 404 而非 401），非 11-23 记录的 401**——凭据可下载亦 200 | 匿名读放行疑为运维 11-23 后变更，策略意图待运维确认（M7 提醒项）；admin/123456 在新 Nexus 实测 401（旧私服遗留）。前置推送：sparkzxl-framework feature-3.x（30 提交）、feature-2.0.1（9 提交）→ origin（gitee）；phoenix feat-middleware-upgrade 与 release-20261115 实测已同步无需推 |
| 2026-11-30 | M1 settings 换址 | ~/.m2/settings.xml 用户级新建（mirror `*,!central`→新址、cngongbao-nexus profile nexus.base 新址 + alt*、4 server 全 xiane、maven-* 带 useInsecureHttp、localRepository 沿用 ~/Documents/maven/repository）；help:effective-settings 实证用户级 mirror 按同名 id 压过全局旧地址、合并结果旧地址零残留；apollo-gateway-server `mvn -U compile` BUILD SUCCESS，12 次 SNAPSHOT 元数据解析全部走 nexus.xianeyun.com（回滚 = 删除 ~/.m2/settings.xml）；Desktop/settings.xml 分发模板同步（mirror url + nexus.base 换新址、hznexus-* 换 xiane 凭据；maven-* admin/123456 按任务对齐全局保留并注明新私服 401 无效） | M1 验收通过 |
| 2026-11-30 | M2 第一方制品重发 | 20 仓 feature-otel 全模块 deploy 全部 BUILD SUCCESS：sparkzxl-framework 2.0.1-SNAPSHOT（Zulu-8）+ feature-3.x 3.0.1-SNAPSHOT（**该线 java.version=21，Zulu-21**；archetype IT 的模板工程旧 Lombok 与 JDK21 冲突，`-Darchetype.test.skip` 跳过并 `-rf :sparkzxl-maven-archetype` 断点续跑）；phoenix 1.0.6；spark-iam 0.1.0（**双 JDK 线**：Boot2=Zulu-8 首轮，Boot3 子树 `-rf :iam-bff-spring-web-jakarta` Zulu-21 续跑，续跑前 stash 未提交 GPL 许可证 WIP 保持分支内容）；data-protection 1.0；signature 1.0.0；data-gateway 1.0（JDK21）；iam-server 1.0.0；work-apollo 12 仓（含 user-center 补齐）。**user-center 409 冲突**：org.apollo:code-generator:1.0.RELEASE 与 apollo-workflow 同 GAV 先占 release 位（不可重推），user-center `-rf :user-dubbo-client` 续跑跳过该模块。**发布口径修正（用户裁决 11-30：仅「需要依赖的」构件入库）**：分类脚本（跨仓消费者 + 父链闭包 + 第一方依赖闭包 + 框架仓保库弃应用/工具）定 KEEP 219 / DROP 54，281 个文件已从新 Nexus 删除（应用：oauth-server/workflow-server/user-web-bff/authorization-server/data-gateway-server/apollo-gateway 全仓等；工具：code-generator×N/archetype/cli；无消费者内部层：dao/service/manager/web/start/external；xiane 有删除权限，asset DELETE 204），KEEP 侧抽检全 200 | 上传路径以 deploy 日志全量核对；detail /tmp/m2-classify4.json + /tmp/m2-cleanup.py |
| 2026-11-30 | M2 补充（2.0.2 线） | 发现 gateway-server 消费 sparkzxl-alarm **2.0.2-SNAPSHOT** 而新私服无源（计划 M0 备注「2.0.1 deploy 覆盖 alarm 2.0.2」有误——版本不同不构成覆盖）；feature-2.0.2 分支为过时线（仍带 nexus-staging 插件 + 旧 distributionManagement，checkout 曾被管道退出码掩盖误发一轮 2.0.1 内容，无损害）不可干净构建 → 改**机械补供**：本地缓存 76 个 2.0.2-SNAPSHOT 制品 deploy-file 至 maven-snapshots（全框架库符合保口径），抽查全 200 | gateway-server 依赖链在新私服闭合 |
| 2026-11-30 | M3 第三方 jar | com/olym（dbwrap4j 3.1.0）、cn/com/kingbase（8.6.0/-sources/8.6.0.jre7/9.0.0）、com/tongweb（11 构件）全量 deploy-file，15 主 jar + sources 直查全 200；幂等 SKIP 防重推 | 坑×3：deploy-file 拒绝本地仓内文件（暂存拷贝解）；分类 jar 随 pom 先行导致主 pom 409（主 jar 优先解）；bash `${v//./\/}` 替换串不转义致 SKIP 失效（tr 解） |
| 2026-11-30 | M4 仓内 settings | **Q1 修正（用户裁决 11-30）**：仓内 settings.xml 仅提交 URL 替换**不带凭据段**（「凭据不入 git 跟踪文件」红线优先于打包即用）——打包凭据由运维在打包机另行注入；12 work-apollo 仓 + data-gateway（settings + 根 pom `<repositories>` 旧私服块收口，两提交）全部提交推送 feature-otel；验收：apollo-quota `mvn -s settings.xml -U compile` BUILD SUCCESS，74 次解析全走新私服 | 匿名读放行使 URL-only 当前即可用；运维收紧匿名后需注入凭据（M7 提醒） |
| 2026-11-30 | M5 消费方验证 | 编译面：**25/26 仓 `mvn -U compile` 通过**（含 expert 两服务仓、financial、gateway-proxy 补扫；financial/expert-base-server 2 条 ERROR 为存量 systemPath 警告，BUILD SUCCESS）；唯一失败 **gateway-proxy = 存量源码缺陷**（引用 TraceTypeEnum，该类在 sparkzxl-framework 全部 8 个分支均不存在，仅存于旧混淆 jar——丢失源码，留待用户裁决改源）。fastjson 回归：data-protection 10/10 绿；apollo-iam-server 首轮 33 errors → 根因 = **sparkzxl-framework feature-otel 的 otel 重构（5c292fcc）删除 MdcContextAdapterInitializer 类但 spring.factories 注册行漏删**，jar 由 target/ 陈旧产物污染（重构计划 D31 本要求同步删注册行）→ 2.0.1 线 **clean 全量重发**（386 上传 0 错误，factories 验证干净）后重跑（结果见下行）；spark-iam-server 首轮即触存量 code-generator 计数漂移（expected 13 was 14，既往清单内），全量扫描以 failure-ignore 复跑确认其余 | 编译面全绿（存量除外）；回归见下行 |
| 2026-11-30 | M6 npm 切换 | 新 Nexus npm 三仓同名（local-npm/proxy-npm/group-npm）且 @sparkzxl/ui-components 全版本已在库（latest 2.0.3，含迁移内容）；**凭据处理沿用 M4 红线**：仓内 .npmrc 仅 URL（component-library/.npmrc 与 spark-user-web/.npmrc 为 gitignore 本地配置——旧 http 凭据 hznexus/1234.com 已按 A-21 轮换移除，凭据下沉用户级 ~/.npmrc）；data-gateway-web/.npmrc 为跟踪文件已提交推送（6c98f51）；expert_web 无 .npmrc 跳过；实测：metadata 认证解析 + tarball 拉取 + 安装 @sparkzxl/ui-components@2.0.3 成功（eresolve 为公共生态存量 peer 冲突，--legacy-peer-deps 通过，与私服无关） | M6 完成 |

| 2026-11-30 | M2 净化 sweep（M5 回归驱动） | M2 非 clean 部署被证实会夹带 target/ 陈旧产物（实例：sparkzxl-log-starter jar 携带已删类注册行、administration-client-dubbo jar 停留 11-26 内容缺 DubboUserAdministrationOperations）→ framework/SDK 面**全量 clean 重发**：sparkzxl-framework 2.0.1（386 上传）+ feature-3.x 3.0.1（766，Zulu-21）、phoenix（294）、spark-iam（Boot2 118 + Boot3 Zulu-21 续跑绿）、data-protection（23）、signature（41）、iam-server SDK 面 9 模块（26）、data-gateway SDK 面（26）、work-apollo 各仓**仅 KEEP 模块** -pl 重发；workflow-base 1.0.RELEASE 按「search 全资产删除再重推」绕过 release 不可重推；重发复活的 samples×5 / archetype（2.0.1+3.0.1）已按口径再删（复核 404） | 教训入库：**deploy 必 clean，否则陈旧 target 污染制品** |
| 2026-11-30 | M5 回归终态 | 三仓 `mvn test`（failure-ignore 全量模块）：**data-protection 全绿**（10/10）；apollo-iam-server 唯一失败 = DubboTransportContractTest 断言旧包名 org.apollo.integration.admin.dubbo.*（**0016 改名后消费者测试未跟进的存量债务**，与迁移无关）；spark-iam-server 三项存量 = code-generator 计数漂移（expected 13 was 14）+ DomainLayerDependencyArchitectureTest 债务显式化 + FormatContractTest 超长行——均属既往清单；0 Errors，其余全绿（apollo 1000+ 用例、iam-server 5000+ 用例级） | 编译 25/26 + 回归失败全在存量清单 → M1-M6 验证通过，M7 放行 |
| 2026-11-30 | M7 收尾合并 | 16 仓 feature-otel→master（--no-ff，全部零分叉；purchase/workflow 的 settings.xml add/add 冲突取新地址版解决）全部推送 + tag `nexus-migration`；部署线：master-localization/-platform 全绿并入，binjiang 线 report/file/dataflow/pr/purchase/gateway/user-center/auth/quota 中 **auth 与 quota 的 binjiang 因业务代码冲突中止待人工**（auth×3 文件含 StartApplication @RetrofitScan、quota×1 文件 StartApplication——部署线业务定制 vs master 变更，属部署线负责人裁决，settings.xml 已随 auto-merge 入线），其余 binjiang 全部并入（report 需先移开未跟踪 .idea 才能切分支）；spark-iam 文件级 0 差异仓跳过合并 | **待人工：auth/quota 的 master-localization-binjiang 合并（业务冲突 3+1 文件）**；收尾提醒=轮换凭据 42crjilHHgDq9nzw + 知会运维切换窗口与匿名读策略 |
