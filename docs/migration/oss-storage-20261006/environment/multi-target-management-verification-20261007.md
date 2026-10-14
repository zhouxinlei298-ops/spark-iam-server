# 服务级多目标管理与验证（2026-10-07）

> 说明：本文档记录服务独立拆分之前的 OSS 结构交付（旧脚本集 0046–0049 与双库方言），该脚本集与 Kingbase 方言脚本已废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建。

## 当前实现

- 管理 API 登记固定服务身份、受控 namespace/group/DataId、ALL/SELECTED 租户范围与显式配置挂载。目标发布队列独立分配版本；管理发布不依赖 Center 自身消费开关。
- schemaVersion=2 携带 serviceCode/tenantScope/tenantIds，配置携带规范化 fileFormat。消费端先校验固定服务身份，租户范围同时保护平台回退及历史位置读取。
- Web 页面增加分发目标列表、编辑与逐目标确认版本；没有目标时显示数据库保存结果。格式多选支持 pdf/jpg/jpeg/png/gif，留空禁止新上传。挂载选择器标明当前配置列表页，并保留其他页已挂载项。
- 目标及挂载 ID 使用字符串返回，避免 JavaScript 大整数精度损失。目标查询移除静默 1000 条截断，避免调度或管理漏掉目标。
- Center、File、Dataflow 的 apollo.oss.runtime.data-id 均显式传入监听器；默认 apollo-oss-config.yaml。专属服务必须同步设置固定 service-code、目标 DataId 与部署允许清单。

## 本轮验证

- Web：type-check、生产 build、修改文件 ESLint、form-validate、sp-component、antdv-semantics 通过。
- 双库 SQL 静态校验通过：合并 0046 的 26 个范围/格式字段、关系索引、最终 schema、执行清单及文档链接一致，0049 不在执行清单。
- File：17 项单元测试通过，包括指定 DataId 的监听/释放、密钥加载及普通上传入口检查。使用 Java 8 和 headless 图片检查。
- Center：77 项测试与反应堆编译通过，包括本轮新增用例、控制器路由、配置分层及请求上下文隔离。Dataflow：7 项单元测试与反应堆编译通过。原临时依赖缓存不完整，先恢复私服依赖；私服旧 SDK 缺少本轮类型时，使用当前本地构建 JAR 替换隔离临时仓库中的对应 JAR，未 install/deploy 到共享仓库。
- 新增回归覆盖：逐目标版本独立、大整数 ID、禁用目标空范围、复用已锁定目标、服务/租户/挂载裁剪、卸载撤销历史资格、三个消费者指定 DataId。

验证日志：`/private/tmp/oss-center-target-final-test.log`、`/private/tmp/oss-file-schema2-final-test.log`、`/private/tmp/oss-dataflow-schema2-online-test.log`、`/private/tmp/oss-web-target-build.log`。临时日志不作为永久部署证据。

## 尚未完成

O3/O3b 仍缺真实事务锁竞争、Nacos CAS/回读与恢复、浏览器及多实例验收。schemaVersion=2 不兼容旧 v1 文档，发布需协调两个 SDK 和三个消费者，不能单独切换文档。

O4 尚未把平台格式策略贯穿普通上传、直传、分片合并后真实内容验证、任务与 MQ 链路；现有 File checkUpload 修复不等同于平台策略链路完成。服务账号供应商管理 API 及最小权限验收、O5/O6 仍未关闭。审计归档启动门禁未满足。

本轮未运行数据库迁移、写入 Nacos 或操作 Bucket/账号，未提交或推送。已升级本地库不重放 0046–0048；新环境使用合并后的 0046 → 0047 → 0048。
