# BlueNet Database Migration

数据库版本化脚本的唯一来源为 `db/`。本目录只负责 Flyway CLI 镜像构建和迁移验证，不是 Maven 模块或常驻服务。

## 版本一致性

后端 Spring Boot 与 CLI 使用相同 Flyway 版本。构建前解析 Maven effective POM：

```bash
cd src/backend
./mvnw -q help:evaluate -Dexpression=flyway.version -DforceStdout
```

当前基线为 Flyway `11.7.2`，预演数据库镜像为 `pgvector/pgvector:pg17`。禁止通过浮动 `latest` 标签构建迁移镜像。

## 构建

在仓库根目录执行，构建上下文必须是 `src/migration`：

```bash
FLYWAY_VERSION=$(cd src/backend && ./mvnw -q help:evaluate -Dexpression=flyway.version -DforceStdout)
docker build \
  --build-arg FLYWAY_VERSION="$FLYWAY_VERSION" \
  -t bluenet-api-migration:local \
  src/migration
```

镜像仅包含官方 Flyway CLI 与 `db/` 中的 SQL，不包含 API jar。

## 本地验证

使用与生产兼容的 PostgreSQL/pgvector 空库执行：

```bash
bash ./src/migration/validate.sh bluenet-api-migration:local
```

验证脚本覆盖首次 migrate、重复 migrate、validate、迁移版本登记和 Java/CLI history 对比。对现有环境副本执行 `info`/`validate` 时不得自动运行 `repair`。
