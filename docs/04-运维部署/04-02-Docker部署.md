# Docker 部署

## 服务架构

```mermaid
flowchart TB
    subgraph Network["Docker Network (bluenet_network)"]
        Nginx["Nginx<br/>:80/:443"]
        Frontend["Frontend<br/>Next.js :3000"]
        Backend["Backend<br/>Spring Boot :8080"]
        Judge["Judge Service<br/>:8090"]
        AI["AI Service<br/>Python :8000"]
        Database["Database<br/>PostgreSQL :5432"]
        Redis["Redis<br/>:6379"]
        MinIO["MinIO<br/>:9000"]
        RabbitMQ["RabbitMQ<br/>:5672"]
    end

    Browser["用户浏览器"]
    Browser -- "CSR 请求" --> Nginx
    Browser -- "页面请求" --> Nginx
    Browser -- "预签名 URL 上传" --> MinIO
    Nginx -- "转发" --> Frontend
    Nginx -- "转发 /api/v1" --> Backend
    Nginx -- "转发 /ai/v1" --> AI
    Frontend -- "SSR 请求" --> Backend
    Backend --> Database
    Backend --> Redis
    Backend --> RabbitMQ
    Backend --> MinIO
    Judge --> RabbitMQ
    Judge --> MinIO
    Judge --> Database
    AI --> Database
    AI --> Backend
```

说明：
- SSR 请求在 Docker 内部网络中使用 `backend` 主机名。
- CSR 请求由浏览器发起，使用 `NEXT_PUBLIC_BACKEND_HOST`。
- 文件直传 OSS 时，浏览器直接使用 `MINIO_PUBLIC_URL` 访问 MinIO，不经过后端。
- 本图为单机（同机）部署视角；生产多服务器集群部署的网络拓扑见 [04-04-集群部署](./04-04-集群部署.md)，逻辑服务架构见 [02-02-技术架构](../02-项目概述/02-02-技术架构.md)。
- 生产环境对象存储使用阿里云 OSS（SDK 访问，无容器节点），本图中的 MinIO 仅用于本地/开发环境。

## Profile 分组

| Profile | 包含服务 | 用途 |
|---------|----------|------|
| `full` | 所有服务 | 完整部署 |
| `infra` | database, rabbitmq, oss | 仅基础设施 |
| `app` | backend, frontend | 仅应用服务 |

## 常用命令

```bash
cd docker

# 启动所有服务
docker compose --profile full up -d

# 仅启动基础设施（本地开发后端）
docker compose --profile infra up -d

# 仅启动应用服务（使用外部数据库）
docker compose --profile app up -d

# 查看日志
docker compose logs -f backend
docker compose logs -f frontend

# 停止服务
docker compose --profile full down

# 重新构建
docker compose --profile full build --no-cache
docker compose --profile full up -d
```

或在项目根目录显式指定：

```bash
docker compose -p bluenet -f docker/docker-compose.yml --env-file docker/.env up -d database redis rabbitmq oss
```

## Docker 环境变量文件

Docker Compose 使用 `docker/.env` 文件加载环境变量。该文件通过 IDEA 运行配置的 `--env-file docker/.env` 参数传入，或在命令行中自动被 Docker Compose 读取。

**重要区别**：
- `docker/.env`：Docker 部署专用，数据库/缓存/消息队列/存储的主机名使用 Docker 容器名（如 `database`、`redis`、`oss`）。
- `src/backend/.env`：本地启动后端专用，主机名使用 `localhost`。

```bash
cp docker/.env.example docker/.env
# 编辑 docker/.env，特别注意 MINIO_PUBLIC_URL 需填写宿主机可访问的外部地址
```

## GitHub App 私钥挂载

若启用 GitHub Issue 同步，需将私钥文件挂载到容器中：

```bash
MSYS_NO_PATHCONV=1 docker run -d \
  --name backend-api-dev \
  --network bluenet_network \
  -p 8080:8080 \
  -v "/host/path/to/bluenet-web-bug-sync-pkcs8.pem:/app/bluenet-web-bug-sync-pkcs8.pem" \
  -e GITHUB_APP_ID=your_app_id \
  -e GITHUB_APP_PRIVATE_KEY_PATH=/app/bluenet-web-bug-sync-pkcs8.pem \
  # ... 其他环境变量
  bluenet-api-service:latest
```

> Windows Git Bash 用户需设置 `MSYS_NO_PATHCONV=1`，避免路径被自动转换。

## 端口映射

| 服务 | 容器端口 | 主机端口 | 说明 |
|------|---------|---------|------|
| Frontend | 3000 | 3000 | 前端服务 |
| Backend | 8080 | 8080 | 后端 API |
| Backend Debug | 8088 | 18088 | 远程调试 |
| PostgreSQL | 5432 | 15432 | 数据库 |
| RabbitMQ | 5672 | 5672 | 消息队列 |
| RabbitMQ UI | 15672 | 15672 | 管理界面 |
| MinIO API | 9000 | 7000 | 对象存储 API |
| MinIO Console | 7001 | 7001 | 管理控制台 |

## 构建后端镜像

```bash
docker build -t bluenet-api-service:latest src/backend
```

## 算法题库迁移与发布校验

包含 V31 算法题库迁移的版本必须同批部署 Backend 与 Judge Service，再部署 Frontend。发布前备份 PostgreSQL 并记录 judge bucket 对象清单；不要只升级其中一个 Java 服务。

迁移不会删除或搬迁历史 `questions/{questionId}/current/` 对象，新增对象写入 `problems/{problemId}/current/`。回滚需停止新服务并恢复数据库备份和上一批服务版本，对象存储无需回滚；备份后的新增业务数据按恢复策略处理。

发布后至少校验：

- 所有算法考核题都有 `algorithm_problem_id`，非算法题该字段为空。
- 判题配置、标准解、测试数据与语言限制已归属 Problem，状态与迁移前一致。
- 历史答案、判题任务、评判和统计数量不变，旧 OSS 对象键可读取。
- 同一 READY 公共题可被两场考核直接复用且不会触发重新生成。
- 派生题独立为 DRAFT，READY 引用题不可原地修改。

## 算法练习资源治理

V32 起考核与练习共用 Judge Service 沙箱，但使用独立 RabbitMQ routing key、队列和练习 listener 容量。练习正式提交与运行仍只传 jobId。

| 参数 | 默认值 | 作用 |
|------|--------|------|
| ALGORITHM_PRACTICE_RUN_INTERVAL_MS | 1000 | 单用户调试间隔 |
| ALGORITHM_PRACTICE_SUBMIT_INTERVAL_MS | 2000 | 单用户正式提交间隔 |
| ALGORITHM_PRACTICE_MAX_INFLIGHT | 2 | 单用户活动练习任务上限 |
| ALGORITHM_PRACTICE_MAX_SOURCE_BYTES | 65536 | UTF-8 源码字节上限 |
| ALGORITHM_PRACTICE_MAX_CUSTOM_INPUT_BYTES | 16384 | 自定义输入字节上限 |
| JUDGE_PRACTICE_CONCURRENCY | 1 | 练习消费者固定并发 |
| JUDGE_PRACTICE_PREFETCH | 2 | 练习消费者 prefetch |

发布顺序为 Judge Service → Backend → Frontend，确保 V32 后任务可由直接 problemId 消费。监控 `algorithm.judge.jobs.published/executed/completed` 的 scene 标签分别观察 ASSESSMENT 与 PRACTICE，指标不携带源码或用例。

## 数据库迁移 Job

全部版本化 SQL 唯一存放于 `src/migration/db`，backend 不再保留副本。本地 IDE/测试通过 `MIGRATION_SQL_PATH` 指向该目录（默认 `../migration/db`）；Compose 将其只读挂载到 `/migration/db` 并设置相同变量。

k3s API 发布通过 `pre-install,pre-upgrade` Helm Hook 创建一次性 `bluenet-api-migration` Job，使用独立的 Flyway CLI 镜像执行 `migrate`，不启动 Spring Boot 或业务 Runner。API 与 migration 镜像由同一提交构建，分别使用 `api-<版本>` 和 `migration-<版本>` 不可变标签。Hook 成功后才更新 API Deployment，主 API 容器固定 `SPRING_FLYWAY_ENABLED=false`。

正常发布固定 `FLYWAY_VALIDATE_ON_MIGRATE=true`、`FLYWAY_OUT_OF_ORDER=false`。现有环境切换前必须在数据库副本执行 `info/validate/migrate` 预演；禁止通用 CD 自动 repair 或通过长期关闭校验掩盖历史问题。

CD 在 Hook 前记录并缩容旧 API。失败 Job 保留并输出诊断日志；仅当发布声明 schema 向后兼容时才恢复旧副本，不兼容迁移失败后保持停服并进入人工恢复。**Helm rollback 只回滚代码与 Kubernetes 资源，不回滚数据库**；不兼容 schema 或数据受损必须停止写入并恢复发布前备份。

## 相关文档

- [04-01-环境配置](./04-01-环境配置.md)
- [04-03-CI-CD自动部署](./04-03-CI-CD自动部署.md)
- [04-06-运维手册](./04-06-运维手册.md)
- [03-07-安全开发规范](../03-开发指南/03-07-安全开发规范.md)
