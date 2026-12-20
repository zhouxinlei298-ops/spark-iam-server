# 本地联调环境（spark-iam-server）

> 定位：本项目本地启动与联调的权威速查。跨项目全局记录见 `~/IdeaProjects/LOCAL_DEV_ENVIRONMENT.md`（不入库）；本文件随仓库演进，命令以本文件为准。
>
> 最后核对：2026-12-20（local profile 8701 本轮实测，health UP）

## 拓扑与端口

| 组件 | 入口 | 说明 |
| --- | --- | --- |
| authorization-server（本项目） | `http://localhost:8701/` | OAuth/OIDC 协议面 + `/bff/**` + `/admin/**`，health `/actuator/health` |
| 配套前端 spark-user-web | `http://localhost:3000/` | link 模式 Vite，代理 `/api` → `8701` |
| 本地 Nacos | `127.0.0.1:8848` | namespace `998b79c4-8597-47ac-851b-b459f2428ad6` |
| 本地 MySQL | `127.0.0.1:3306` | 库 `apollo_local_iam` |
| Dubbo | `:20888` | 注册与配置中心同上 Nacos |

## 启动（Java 8 + local profile）

常规环境：

```bash
cd spark/spark-iam-server
export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"
export APOLLO_SECURITY_KEY_DIR="$PWD/security"
cd authorization-server
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

DSH 等受限写沙箱内（`mvn spring-boot:run` 会因写 Maven 本地仓库 tracking 文件失败，2026-12-20 实测）改用离线打包 + `java -jar`：

```bash
cd spark/spark-iam-server
export APOLLO_SECURITY_KEY_DIR="$PWD/security"
JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" mvn -o -pl authorization-server -am package -DskipTests
mkdir -p /private/tmp/spark-iam-home
cd authorization-server/target
APOLLO_SECURITY_KEY_DIR="$(cd ../.. && pwd)/security" \
  "$JAVA_HOME/bin/java" -Duser.home=/private/tmp/spark-iam-home \
  -jar spark-iam-server.jar --spring.profiles.active=local
```

启动硬性要求：

- `APOLLO_SECURITY_KEY_DIR` 必须指向仓库根 `security/`（keyring/保护密钥物料，缺失启动失败；不入库）。
- 沙箱/受限写环境必须同时整体重定向 `-Duser.home=/private/tmp/spark-iam-home`（先建目录）：缺失时 Dubbo 元数据缓存写 `~/.dubbo`、Nacos 写 `~/nacos`、应用写 `~/logs` 周期失败并无限重试刷 WARN 全堆栈（health=200 假象）。
- 启动后 60 秒两次采样日志增量，超过约 1MB/min 立即停服排查。
- 本地 profile 的部署契约：`browserOrigin=http://localhost:3000`、`issuer=http://localhost:3000/api`、`internalBaseUri=http://127.0.0.1:8701`，与配套前端强相关，改动需同步前端与数据库登记值。

## 健康检查与端口

```bash
curl -sS http://localhost:8701/actuator/health   # {"status":"UP"}
lsof -nP -iTCP:8701 -sTCP:LISTEN
lsof -nP -iTCP:20888 -sTCP:LISTEN
```

## 联调约定

- 功能开发与联调一律以本地环境契约启动：authorization-server `8701`（local profile）↔ `spark-user-web` `3000`（link 模式）；`/bff/**`、Cookie、CSRF、租户切换契约保持不变。
- 服务启动后保持运行、交由用户验收；只有确认归属自己的进程才能停止或重启。
- 浏览器验收保持只读：不点击保存、删除、提交等写库操作；凭据只在登录页输入，MFA 触发时停止并由用户处理。
