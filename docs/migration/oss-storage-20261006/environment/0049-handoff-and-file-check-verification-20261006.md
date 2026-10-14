# 0049交接与File消费校验增量证据

> 说明：本文档记录服务独立拆分之前的 OSS 结构交付（旧脚本集 0046–0049 与双库方言），该脚本集与 Kingbase 方言脚本已废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建。

2026-10-06。本轮只交付SQL/生成准备并修复不依赖新字段的既有File校验；没有迁移、代码生成、数据库/Nacos写入、桶/账号变更、依赖安装发布、提交或推送。

## 仓库边界

| 目标仓库 | 当前分支 / HEAD | 本轮变化与验证 |
| --- | --- | --- |
| sparkzxl-framework | feature-2.0.1 / 592524555570051ba8799ce8cd842c569cec85fe | 未新增SDK修改；核对工作区及diff-check，既有36项/package与真实两桶证据继续引用前序记录，本轮不重跑。 |
| apollo-user-center | feat-passkey / fc1123eb4bbf1f9b620a7e11911947372d6faa52 | 0049双库、交接契约/文档、范围评审/计划及manifest增量；JDK8独立reactor执行清单3项通过。 |
| apollo-user-web | feat-passkey / e4b2263daf748dc24eb358cd9a77b264af31283c | 本轮未新增修改；核对工作区及diff-check，等待生成交接后的管理UI联动。 |
| work/phoenix-framework | feat-localization-adaptive / fcef18cad9bb0aa3814a54129def0f78d7f4a288 | 未新增SDK修改；核对工作区及diff-check，前序验证不冒充本轮重测。 |
| apollo-user-project/apollo-file | feat-oss-refresh / 37768d390285ef9d09068877cb182dfdec747ead | 普通/H5/历史替换检查及内容读取失败拒绝；JDK8独立reactor16项通过，package通过。 |
| apollo-dataflow | spark-iam-migration / 02374e55b3f2f4662ace03d5c58dec1533a5e200 | 本轮未新增修改；核对工作区及diff-check，等待格式/范围契约接入。 |

work/apollo/apollo-file还有localization / e08b84f旧checkout，不是本计划已有OSS消费改造的目标，本轮未修改该副本。所有原有.idea、OSS工作区及secret/oss-config.key的AM暂存状态保留；没有输出秘密内容。

## SQL与生成交接验证

[0049交接](../0049-handoff.md)包含双库增量SQL、完整语义、预/后验、索引与约束、迁移/回退和六表生成清单；两库登记CONDITIONAL，未发现编号冲突。新增两关系表14列、已有四表12列，共26列；另调整既有DataId注释。无consumer_services、平台大小字段或自动授权/回填语句。当前0048 schema-contract保留，0049独立交接契约不表示数据库已升级。

一次性 Python 静态校验已执行通过，覆盖26列声明/默认值/注释、两表索引、manifest完整性和交接链接。该验证脚本属于测试执行资产，验证完成后删除，不进入提交。此为静态一致性检查，不是数据库语法执行或双库迁移后验。

Center命令（在Center根目录）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home /usr/local/maven/bin/mvn -o -Dmaven.repo.local=/private/tmp/oss-maven-repository -pl authorization-server -am -Dtest=SparkIamMigrationExecutionManifestContractTest -Dsurefire.failIfNoSpecifiedTests=false test
```

3项通过，0失败/错误/跳过，reactor成功。日志/private/tmp/oss-0049-manifest.log。未重跑此前81项，不能将3项写成当前全量结果。

## File真实调用链修复与验证

旧uploadFile未调用checkUpload；H5 Controller单独调用，历史替换在删除旧对象前未验证。现将检查集中在uploadFile服务入口，H5移除重复扫描，历史替换先校验再查询/删除/写入。启用消费服务file.security.check时，超限、无效大小能力参数、空文件、未知/未覆盖真实类型、文件后缀与内容不符均拒绝；file.security.size仍属于消费服务，未写入平台OSS或Nacos策略。支持目录保持既有PDF/JPG/JPEG/PNG/GIF，大小写规范化。未启用消费服务检查时保持原开关语义，不能声称平台格式规则已启用。

FileSecurityUtil既有内容检查遇到IOException曾返回无恶意内容，现返回拒绝结果并仅记录固定错误信息；不输出异常正文。此修复不代表完整恶意内容检测，原二进制解码/PDF检测继续保留。

新增10项回归：超限普通上传无对象/DB副作用、大小边界及大写后缀、未知类型/伪造MIME、重命名内容、双后缀、空内容、NaN配置、开关关闭语义、历史替换验证先于删除、读取失败拒绝。修复前10项中8项失败（/private/tmp/oss-file-check-red-headless.log），修复后与原监听/根密钥6项共16项通过，0失败/错误/跳过。初次运行图像测试因macOS非headless AWT导致JVM退出，改用headless后得到稳定断言结果，未将该环境失败当作代码缺陷。

File命令（在File根目录）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home /usr/local/maven/bin/mvn -o -Dmaven.repo.local=/private/tmp/oss-maven-repository -pl apollo-file-server -am -DargLine=-Djava.awt.headless=true test
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home /usr/local/maven/bin/mvn -o -Dmaven.repo.local=/private/tmp/oss-maven-repository -pl apollo-file-server -am -DskipTests package
```

日志/private/tmp/oss-file-check-green.log、/private/tmp/oss-file-check-package.log；package为测试通过后的打包，不另算测试证据。外部存储与数据库均为mock，未进行真实普通上传、应用启动或浏览器验收。

## 仍待交接和实现

0049迁移与生成须由用户本轮明确安排，未手写生成骨架。Definition/transport/queue/subscriber的动态目标、按目标裁剪/历史继承/多目标调度、租户范围运行时强制校验、三服务格式策略和直传/分片回读完成仍待实施。此次checkUpload补丁不覆盖未接入的直传、单片、多片、任务/MQ，不关闭O4。真实DB/Nacos/三服务/浏览器/多实例和供应商账号管理适配仍未验收；审计归档启动门禁不满足。

## 用户后续确认、基线合并和第二轮生成

用户确认本地0049已执行，并要求后续开发/测试不再执行。两库0046已合并26列及两关系表，0048补最终改名字段后验，manifest移除0049；原稿在history/0049-applied-local，仅保留执行历史。最终schema-contract已更新，代理未自行执行迁移。合并后的静态检查已执行通过；替代脚本也按测试执行资产处理，验证后删除，不入库。

用户随后明确授权现有MybatisPlusGenerator、作者zhouxinlei；模块5生成78文件，输出目录/private/tmp/apollo-oss-range-format-generated-j0165s5_。合入10个新持久层文件及4实体12字段，未覆盖已有Mapper/队列/业务，未接入通用Controller/Service/DTO/VO。新关系Mapper忽略请求租户拦截，范围tenant_id无自动填充，实体优先Lombok。26字段映射/类型和唯一@TableId静态审查通过。完整清单见../range-format-generation-result.json；只使用现有数据源进行生成器元数据读取。

Center执行清单、快照构建器、请求上下文和配置放置共12项通过，0失败/错误/跳过，独立reactor成功，日志/private/tmp/oss-range-format-generation-test.log。本次不是此前81项的全量重测，也不是多目标运行时或真实数据库/Nacos验收。前文“未生成/未迁移”及旧0049清单描述为交付时记录，当前以本节为准。

## 2026-10-07用户纠正

以上普通/H5/历史替换集中调用checkUpload的记录为历史实现，现已撤销通用服务中的识别检查。file.security.size仅限制独立文件识别，不限制普通附件上传；识别接口本身的超限、内容与配置检查保留。后续普通上传的OSS格式策略必须独立接入，不能复用识别规则来施加大小限制。
