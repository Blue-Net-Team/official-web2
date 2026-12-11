## 1. 基线与兼容性预演

- [x] 1.1 从 Maven effective POM 确认当前 Flyway 版本及对应官方 CLI 镜像标签，记录 PostgreSQL/pgvector 预演环境和版本一致性检查方法；仅复用 Maven 版本信息，不新增 migration Maven 模块。
- [ ] 1.2 在现有环境的数据库副本上分别执行目标 CLI 的 `info` 与 `validate`，记录 checksum、缺失迁移和乱序状态；若失败，列出原 SQL 恢复或单独受控修复方案，禁止自动 repair 生产库。
- [x] 1.3 为 Helm chart 增加失败的渲染测试基线：独立 migration 镜像缺失时拒绝渲染，Job 使用 CLI 最小环境，API 保持 `SPRING_FLYWAY_ENABLED=false`，密码仅通过 Secret 引用。

## 2. 独立 migration 目录与 CLI 镜像

- [x] 2.1 将全部既有 SQL 原样移动至 `src/migration/db`，记录移动前后文件名、内容 hash 和 Flyway checksum 对比结果，并确认 backend 不再保留 SQL 副本。
- [x] 2.2 将 Spring Flyway locations 改为 `filesystem:${MIGRATION_SQL_PATH:../migration/db}`，统一 DBIntegrationTest 与迁移集成测试的 filesystem 路径解析，验证默认 Maven/IDE 工作目录及显式绝对路径均可读取。
- [x] 2.3 更新 Docker Compose：将 `../migration/db` 只读挂载到 API 容器 `/migration/db` 并设置 `MIGRATION_SQL_PATH=/migration/db`，验证本地 Spring 自动迁移行为不变。
- [x] 2.4 新增 `src/migration/Dockerfile` 与 `.dockerignore`，以 `src/migration` 为构建上下文，通过 build argument 固定 Flyway 版本，执行 `COPY db /flyway/sql`，不复制 API jar，并配置非 root 运行所需安全设置。
- [x] 2.5 增加迁移镜像验证入口/脚本：在 pgvector/PostgreSQL 空库执行 migrate、重复 migrate 和 validate，并检查全部现有迁移版本均成功登记。
- [x] 2.6 增加 Java Flyway 与 CLI 空库迁移结果对比验证，检查最终 schema 及 `flyway_schema_history` 的版本、描述和 checksum 一致。

## 3. Helm 一次性 CLI Job

- [x] 3.1 扩展 `values.yaml` 的 migration schema，加入独立 repository/tag/digest/pullPolicy、CLI args 和最小 Flyway 环境配置，移除对完整 API env 的继承约定。
- [x] 3.2 修改 `migration-job.yaml` 使用独立迁移镜像和 `migrate` 子命令，缺少 migration 镜像时 fail 渲染，并保留 Hook 等待、成功清理、失败保留及超时配置。
- [x] 3.3 更新生产与本地 k3s API values：配置 CLI JDBC URL、Secret 凭据、`filesystem:/flyway/sql`、baseline、validate=true、outOfOrder=false，删除所有 Spring migration 参数。
- [x] 3.4 运行 Helm lint/template 和渲染测试，验证首次安装与升级 Hook、不可变镜像、无无关敏感 env、无明文密码及 API 禁用启动迁移。

## 4. CI/CD 构建与发布链路

- [x] 4.1 修改 API CI 的 paths/changes 检测，同时覆盖 `src/backend/**` 与 `src/migration/**`；增加 SQL-only 变更会触发测试、镜像构建及部署的验证。
- [x] 4.2 修改 API CI，在同一提交中解析 Maven Flyway 版本、以 `src/migration` 为上下文构建 `bluenet-api-migration` 并推送带不可变标签的 GHCR 镜像，同时保留 API 镜像现有流程。
- [x] 4.3 修改 `cd-api.yml` 拉取并推送迁移镜像至 ACR（`migration-<API版本>`），向可复用部署工作流传递独立 migration repository/tag。
- [x] 4.4 修改 `cd-helm-deploy.yml` 向 Helm 注入 migration 镜像；在 Helm 失败时采集 migration Job/Pod 日志，在 Summary 中记录两个镜像版本和迁移结果。
- [x] 4.5 完善 API 缩容门禁：记录原副本数，等待零 Pod 超时则退出且不启动迁移；增加“旧 API 与部分新 schema 兼容”输入，普通迁移失败自动恢复原副本，不兼容迁移失败保持停服并输出人工恢复提示。

## 5. 清理与文档

- [x] 5.1 在 CLI Job 全链路验证通过后删除 `FlywayMigrationRunner` 及废弃 Spring migration profile 配置；运行本地 IDE/Compose 与 DBIntegrationTest，确认 Spring Flyway 仍从新 filesystem 路径完成相同迁移。
- [x] 5.2 更新 `deploy/README.md`、chart README、集群运维文档和 Docker 部署文档，说明 `src/migration/db` 唯一 SQL 来源、双镜像、正常校验策略、失败 Job 排查、兼容/不兼容失败恢复及 Helm 不回滚数据库的边界。

## 6. 端到端验收

- [x] 6.1 在测试集群验证首次安装、无待迁移升级和含新增测试迁移的正常升级，确认 Job 成功后才更新 API，且成功 Job 自动清理。
- [x] 6.2 分别注入 checksum 错误、SQL 失败和 Job 超时，确认新 API 不更新、失败日志可获取；验证兼容模式恢复旧副本、不兼容模式保持停服及缩容超时不启动迁移。
- [x] 6.3 验证迁移成功但新 API rollout 失败时的兼容回滚路径，并确认文档中的不兼容数据库恢复路径不依赖单纯 Helm rollback。
- [ ] 6.4 生产切换前完成数据库备份、旧镜像/Helm revision/副本数记录和副本库最终预演，经用户确认后在低峰期执行首次 CLI 发布并核验 API readiness 与核心业务。
