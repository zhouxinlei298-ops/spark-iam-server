# O1交接验证记录

> 说明：本文档记录服务独立拆分之前的 OSS 结构交付（旧脚本集 0046–0049 与双库方言），该脚本集与 Kingbase 方言脚本已废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建。

2026-10-06；当前仅SQL/文档交接，未实施SDK或业务代码。

| 证据层级 | 操作 | 结果及边界 |
| --- | --- | --- |
| 本地依赖解析 | JDK8，各服务分别`mvn -o -pl authorization-server / apollo-file-server / apollo-dataflow-service dependency:tree`（各自仓库执行） | 三次SUCCESS；依赖树见同目录文件，不证明部署依赖 |
| SQL静态检查 | 对照schema-contract.json核对双库6表全部246个字段注释、8个附件列、索引声明、4字典编码及manifest目录精确覆盖 | PASS；不证明SQL可在真实数据库执行 |
| 文档检查 | 交接Markdown相对路径、git diff --check | PASS；无新增生成骨架，已有无关差异保留 |
| 现有迁移清单契约测试 | `JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home mvn -o -pl authorization-server -am -Dtest=SparkIamMigrationExecutionManifestContractTest -Dsurefire.failIfNoSpecifiedTests=false test` | BUILD SUCCESS；3测试0失败/0错误，非全量测试或打包；SQL没有执行 |
| 真实MySQL / Kingbase | 未执行迁移、预检或后验 | 待用户安排目标库/schema及执行 |
| OSS / Nacos / 浏览器 / 多实例 | 未操作 | 没有真实验收证据，不能标为完成 |

完整测试日志本轮保留于`/private/tmp/oss-o1-manifest-test.log`，临时目录不是长期归档；复验使用上方命令。后续O2/O2b必须分别提交两SDK测试结果，不可拿本次manifest测试代替。

## O1b代码生成验证（2026-10-06）

用户明确授权代理执行现有MybatisPlusGenerator（模块5、作者zhouxinlei），并确认表已建好。

- code-generator使用JDK8离线编译成功；现有生成器从本机MySQL apollo_admin元数据生成91个文件，进程退出码0。
- 六表123字段与schema-contract.json逐字段核对名称/Java类型通过；TINYINT为Integer、BIGINT为Long、DATETIME为LocalDateTime。
- 合入30个持久层文件，XML解析及namespace核对通过；附件仅合并8个新增字段，原Mapper/Repository/业务链路保留。
- `JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home mvn -o -pl authorization-server -am -DskipTests compile`：BUILD SUCCESS。该结果是编译验证，未运行新增行为测试或真实OSS验收。
- `git diff --check`通过；未改生成器源文件、未运行数据库迁移或其他远端操作。

生成产物位置及文件清单见generation-result.json；编译日志为/private/tmp/oss-generated-compile.log。内部表及配置表的通用HTTP生成产物未接入运行源码。

## 0048表名调整验证（2026-10-06）

JDK8离线Maven `-pl authorization-server -am -Dtest=PhaseZeroArchitectureBaselineTest,SparkIamMigrationExecutionManifestContractTest -Dsurefire.failIfNoSpecifiedTests=false test`：7项通过，0失败/错误，同时完成中心及反应堆依赖编译。首次额外基线检查发现O1b新增六表未登记，补齐已生成持久表后重跑通过。运行源码Java/XML旧物理名称引用为0，目标实体映射及租户清理/缓存SQL一致，`git diff --check`通过。0048双库SQL及回退步骤已准备，未执行数据库迁移；没有真实DB行数、结构和历史文件读取验收证据。历史verify快照及已建0046未改写。

## Java命名规范化与0048状态（2026-10-06）

用户确认0048已执行，属于用户提供的环境状态，本代理未执行DDL或独立核验库后验。FileUploadSession、AttachmentRecord及其Mapper/XML、Repository/Impl、VO、缓存builder、成员变量和测试引用已统一为OssUploadSession、OssUploadRecord。现有FileOperate/FileChunk链路和路由继续复用。旧Java类型无运行源码残留；旧Redis实体缓存通过新`oss_upload_record:v2`前缀隔离，部署排空旧实例，旧键最长8小时自然过期。

验证命令：JDK8离线Maven `-pl authorization-server -am -Dtest=FileChunkServiceImplTest,TenantCacheEvictionServiceTest,StageOneContractBoundaryTest,PhaseZeroArchitectureBaselineTest,SparkIamMigrationExecutionManifestContractTest -Dsurefire.failIfNoSpecifiedTests=false clean test`。15项通过，0失败/错误，BUILD SUCCESS；clean移除旧类target残留，编译产物旧类名扫描为0。日志`/private/tmp/oss-java-rename-clean-test.log`；`git diff --check`通过。没有真实Redis缓存失效、DB后验或历史文件读取验收证据。

## O3b代码及local只读环境验证（2026-10-06）

两套框架不再定义Apollo DataId。发布队列、快照构建、CAS/回读worker和三服务监听/健康信息已实现；平台管理自动入队与刷新入口尚未接入。当前开关未启用，没有数据库写入/Nacos发布。

- Sparkzxl和Phoenix各34项针对性单测通过。
- 中心队列7、快照5、worker7、监听3、字典5、架构3，加平台权限3，共33项测试通过；apollo-file和apollo-dataflow各3项监听测试通过，各仓库反应堆编译通过。
- 集成验证使用隔离仓库/private/tmp/oss-maven-repository中的当前SDK产物，没有安装共享本地SDK或远端发布。SDK源POM及当前打包JAR复制进隔离仓库，其他缓存依赖引用原仓库。
- 以中心bootstrap-local.yml进行只读环境检查。本地Nacos目标DataId404；MySQL当前6表存在、旧表不存在、字典4行；配置/绑定/发布目标/任务表均空。上传记录39行全部UNRESOLVED。没有执行迁移或回填。

长期证据：environment/publication-consumer-test-summary-20261006.txt、nacos-local-readonly-preflight-20261006.json、database-local-readonly-preflight-20261006.json。只读复验由一次性脚本完成，使用本地配置获取连接参数，日志不打印凭据或配置正文；脚本验证后删除，不入库。当时需要Python PyYAML/pymysql及环境连接条件。

复验中心：JDK8 Maven `-o -Dmaven.repo.local=/private/tmp/oss-maven-repository -pl authorization-server -am test -Dtest=OssPublicationWorkerTest,DatabaseOssPublicationQueueTest,DatabaseOssPublicationSnapshotBuilderTest,ApolloOssNacosSubscriberTest,OssPurposeDictionaryPolicyTest,SpringConfigurationPlacementTest,RequestContextIsolationTest -Dsurefire.failIfNoSpecifiedTests=false`。两服务分别在自身仓库使用`-pl apollo-file-server -am`及`-pl start -am`，选择`-Dtest=ApolloOssNacosSubscriberTest`。隔离仓库是临时验证环境，正式重建需先完成两SDK打包和隔离依赖准备。

边界：Mock测试不能证明真实数据库锁竞争、Nacos CAS/回读失败恢复、三个服务运行、多实例或浏览器。39条旧记录不能按当前测试桶猜测回填；历史来源及权限验收仍待完成。O3/O3b为部分实现/部分验证，OSS总体验收及审计门禁尚未满足。
