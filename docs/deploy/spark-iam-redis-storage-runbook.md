# spark-iam-server Redis 存储接入

`spark-iam-server` 已通过 `iam-redis-spring-boot-starter` 接入 SparkIAM Redis 自动配置。应用不应自行创建 `AuthorizationService`、`SsoSessionStore` 或 Flow lease store；这些 Bean 由框架根据存储模式装配。

生产多实例部署必须同时满足：

```yaml
spark-iam:
  authorization-server:
    production-mode: true
    storage-mode: redis
  sso:
    storage-mode: redis
  flow:
    enabled: true
    session:
      storage-mode: redis
  redis:
    key-prefix: spark-iam:<environment>:
```

Redis 连接由宿主的 Spring Data Redis 配置提供。`iam-redis` 使用独立的 `iamRedisTemplate` 和统一序列化配置；业务代码不得改用普通业务 `RedisTemplate` 读写 SparkIAM key。key prefix 必须在同一部署的所有副本保持一致，不要把密码、token、state 或完整协议 URL 放入 prefix、日志或指标。

启动期 `ApolloIamStorageContractValidator` 会在 `production-mode=true` 时拒绝以下情况：授权服务器、SSO 或启用的 Flow 使用内存存储；缺少 Redis 连接工厂；缺少 Redis key prefix。PAR、WebAuthn、social 和 OAuth2 state 等可选 Redis 能力仍按各自的 `spark-iam.*` 开关启用，并由框架自动配置提供 Store。

上线前验证：

1. 所有实例读取同一份 Nacos 配置，并核对 `spark-iam.redis.key-prefix` 完全一致。
2. 启动日志确认没有 `InMemoryAuthorizationService` 或 `InMemorySsoSessionStore` Bean。
3. 使用两个实例分别完成 authorize、callback、token、refresh、logout 和 SSO session resolve。
4. 配置 `IAM_REAL_REDIS_HOST` 等环境变量运行 SparkIAM 的真实 Redis 测试；未配置时只能报告编译和 mock/Fake Redis 结果。
