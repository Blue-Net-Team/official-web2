## Context

当前 API chart 已通过 `pre-install,pre-upgrade` Helm Hook 创建 `bluenet-api-migration` Job，API 容器也已在 k3s values 中设置 `SPRING_FLYWAY_ENABLED=false`。但 Job 复用 API 镜像，通过 `migration` profile 启动完整 Spring Boot 上下文，依赖 `FlywayMigrationRunner` 退出；因此迁移过程仍可能加载消息模板、系统用户初始化及其他业务 Bean。

当前生产 Job 还设置 `SPRING_FLYWAY_VALIDATE_ON_MIGRATE=false` 和 `SPRING_FLYWAY_OUT_OF_ORDER=true`，CD 在 Helm 前无条件将旧 API 缩容到零。迁移失败会阻止 Deployment 更新，但不会自动恢复旧副本；Helm 回滚也只管理 Kubernetes 资源，不能撤销已提交的数据库变更。

约束：

- 全部迁移脚本移至 `src/migration/db` 并作为唯一来源，backend 不保留 SQL 副本；AI、Judge 不各自迁移数据库。
- `src/migration` 是普通构建目录，不新增 Maven 模块、资源 jar 或 Spring Boot 应用。
- 本地开发、Docker Compose 和 `DBIntegrationTest` 仍依赖 Spring Flyway，不能全局关闭或移除相关依赖。
- PostgreSQL 使用 pgvector 镜像/扩展，空库验证必须使用兼容的 PostgreSQL 环境。
- 数据库密码继续引用 `bluenet-postgres` Secret，不进入镜像、values 或 CI 日志。
- API 镜像与迁移镜像必须来自同一提交，防止代码与 SQL 版本错配。

## Goals / Non-Goals

**Goals:**

- 让生产迁移 Job 只加载 Flyway CLI 和 SQL，不启动业务应用上下文。
- 将迁移脚本、CLI 版本和 API 版本绑定为可追溯、不可变的发布产物。
- 保持迁移成功才更新 API 的门禁，并改善失败日志和旧 API 恢复行为。
- 正常发布默认启用校验、禁止乱序迁移，同时保留显式、受控的历史兼容入口。
- 保持本地开发与 DB 集成测试行为不变。

**Non-Goals:**

- 不重写、重编号或自动 repair 既有 Flyway 迁移。
- 不引入 ArgoCD、独立迁移服务、数据库 Operator 或长期运行的 migration Controller。
- 不承诺数据库自动回滚，也不把 `helm rollback` 当作数据恢复工具。
- 不在本变更中改造所有历史迁移为 expand/contract，或实现通用零停机数据库发布平台。
- 不改变 AI/Judge 对数据库的现有所有权和使用方式。

## Decisions

### D1：使用独立、版本锁定的 Flyway CLI 镜像

新增 `src/migration/Dockerfile` 和 `.dockerignore`，以固定版本的官方 Flyway CLI 镜像为基础，仅复制同目录 `db/` 到 `/flyway/sql`，不复制 API jar。构建上下文为 `src/migration`，因此 Dockerfile 只使用 `COPY db /flyway/sql`，无需跨目录引用 backend。

既有 SQL 从 `src/backend/src/main/resources/db/migration` 原样移动到 `src/migration/db`，文件名、内容和 checksum 不因目录调整而变化。该目录是唯一 SQL 来源，不新增 Maven 模块，也不通过资源 jar 或 SQL 复制维持 backend classpath。

CI 从 Maven effective POM 解析当前 Flyway 版本并作为 build argument 传入，避免 pom 与 Dockerfile 各维护一份版本。基础镜像必须显式指定版本，禁止 `latest`。镜像逻辑名为 `bluenet-api-migration`；ACR 可沿用现有仓库，以 `migration-<API版本>` 不可变标签区分，API 与 migration 镜像在同一 CI 阶段构建和推送。

选择独立镜像而非 ConfigMap/通用镜像挂载，是因为 SQL 需要随提交不可变发布，且避免 ConfigMap 更新时机、大小限制及版本漂移。选择 CLI 而非继续复用 API 镜像，是为了彻底移除业务 Bean 初始化和非数据库配置依赖。`src/migration` 同时承担 SQL 所有权和镜像构建职责，比仅在 backend 增加第二个 Dockerfile 更彻底地分离迁移交付物。

### D2：Helm Job 直接调用 CLI，迁移配置与 API 解耦

`migration` values 增加独立的 `image`、`args` 和 Flyway 环境配置。Job 复用通用 podSpec 的调度、安全与拉取密钥能力，但容器镜像切换到 `migration.image`，参数为 CLI 子命令 `migrate`，不再传入任何 `--spring.*` 参数。

migration Job 的环境变量不再拼接完整 API `.Values.env`，而是显式声明最小集合：

- `FLYWAY_URL`：集群内 PostgreSQL JDBC URL。
- `FLYWAY_USER` / `FLYWAY_PASSWORD`：数据库账号及现有 Secret 引用。
- `FLYWAY_LOCATIONS=filesystem:/flyway/sql`。
- `FLYWAY_BASELINE_ON_MIGRATE=true`：保持已有非空库首次接入行为。
- `FLYWAY_VALIDATE_ON_MIGRATE=true`、`FLYWAY_OUT_OF_ORDER=false`：正常发布默认值。

同一 values 文件中的少量数据库连接配置重复是可接受的，以换取迁移容器不会继承 JWT、OSS、邮件、GitHub 等无关配置和 Secret。Chart 在未设置 migration 镜像时必须渲染失败，禁止悄悄回退到 API 镜像。

### D3：保留生产与本地/测试的边界

生产及本地 k3s API Deployment 继续设置 `SPRING_FLYWAY_ENABLED=false`。CLI Job 验证通过后，删除 `FlywayMigrationRunner` 以及 values 中 Spring `migration` profile 参数。

`application.yml` 的 Flyway locations 改为 `filesystem:${MIGRATION_SQL_PATH:../migration/db}`，保持本地 IDE 与测试使用 Spring Flyway 的能力；生产 k3s 因 Flyway 已禁用，不读取该路径。不同 IDE 工作目录可通过 `MIGRATION_SQL_PATH` 指向仓库内 `src/migration/db` 的绝对路径，避免依赖启动目录。

`DBIntegrationTest` 及迁移集成测试继续使用 Java Flyway API，但所有 `filesystem:src/main/resources/db/migration` 统一改为同一个 filesystem 路径解析方式。Docker Compose 为 API 容器只读挂载 `../migration/db:/migration/db`，并设置 `MIGRATION_SQL_PATH=/migration/db`。Maven 中 Flyway 依赖用于本地和测试，不能因生产 CLI 化而直接删除。

### D4：先验证历史兼容性，再收紧校验

实施先在现有环境的脱敏副本上使用目标 CLI 镜像执行 `info`、`validate`，再执行完整迁移预演；同时用 Java Flyway 与 CLI 分别迁移空库，对比最终 schema 和 `flyway_schema_history` 的版本、描述、checksum。

正常发布开启 validate 并关闭 out-of-order。若现有环境存在历史 checksum 漂移，优先恢复已应用脚本原内容并通过新增修复迁移解决；任何一次性 `repair` 或乱序补跑都必须是单独审批的人工操作，不得写入通用 CD 自动执行，也不得通过长期关闭 validate 掩盖。

### D5：迁移门禁与旧 API 恢复按 schema 兼容策略处理

API CD 先推送两个镜像，再运行 Helm。Helm `--wait` 继续等待 pre-upgrade Job，失败则不更新 Deployment。无待执行迁移时 CLI 正常退出并继续发布。

对普通、向后兼容的迁移，CD 在缩容前记录旧 API 副本数；若缩容后未能在限定时间内达到零 Pod，发布直接失败。迁移 Hook 失败且本次变更声明旧 API 与新/部分新 schema 兼容时，CD 恢复原副本数并输出失败 Job 日志。若迁移包含不兼容变更，发布必须显式关闭自动恢复，失败后保持停服并进入人工数据库/版本恢复流程，不能盲目拉起旧代码。

成功 Hook 继续由 `hook-succeeded` 清理；失败 Job 保留用于 `kubectl logs/describe`，CD Summary 在失败时采集日志。默认超时和 `backoffLimit=0` 保持，长迁移需在发布前单独评估 `activeDeadlineSeconds`。

### D6：代码回滚与数据库恢复分离

迁移成功但新 API readiness/rollout 失败时，可以先停止继续发布，再依据 schema 兼容性决定：

- 向后兼容：Helm 回滚 API 与 migration release 记录中的旧版本，旧 API 可继续运行；已提交的新 schema 保留。
- 不兼容或数据受损：停止新旧写入，使用发布前备份和既定恢复流程，不执行盲目 Helm rollback。

Migration 镜像本身不随 Helm rollback 重跑旧 SQL；历史 migration Job Hook 的重新执行必须仍然满足 Flyway 校验和迁移规则。

## Risks / Trade-offs

- [现有数据库 checksum 与当前 SQL 不一致，开启 validate 后首次发布会失败] → 在任何生产切换前对副本执行 validate；将历史修复作为独立、可审计步骤，不自动 repair。
- [CLI 与 Java Flyway 版本或数据库模块行为不一致] → CI 从 Maven 解析同一版本，执行空库双路径 schema 对比和现有库副本预演。
- [额外镜像增加构建、推送和 chart 配置复杂度] → 复用现有 API CI/CD、ACR 凭据和不可变标签规则，仅增加一个轻量构建目标。
- [PostgreSQL 失败可能留下部分已提交变更，自动恢复旧 API 并不总安全] → 以 schema 兼容标志控制自动恢复；不兼容迁移保持停服并要求备份恢复。
- [600 秒 Job 超时不适合未来大批量数据迁移] → 发布前按迁移类型评估超时；长事务/非事务 DDL 单独演练，不通过无限延长超时掩盖风险。
- [独立 migration.env 与 API 数据库配置可能漂移] → Helm 渲染测试比较二者目标数据库，并只允许 Secret 引用承载密码。
- [filesystem SQL 路径依赖 IDE、Maven 或容器工作目录] → 使用统一 `MIGRATION_SQL_PATH` 覆盖入口，Compose 固定挂载到 `/migration/db`，测试统一封装路径解析并验证非 backend 工作目录。
- [SQL 移至新目录后，仅修改 migration 的提交未触发 API 发布] → API CI/CD 的 paths/changes 检测同时包含 `src/backend/**` 和 `src/migration/**`，增加 SQL-only 变更测试。
- [成功 Hook 自动删除导致事后审计信息减少] → CD 记录镜像版本与迁移结果；失败时保留 Pod/Job 并采集日志。

## Migration Plan

1. 构建目标 CLI 镜像，在 pgvector/PostgreSQL 空库执行 migrate、重复 migrate 和 validate，并与 Java Flyway 结果比较。
2. 原样移动 SQL 到 `src/migration/db`，更新本地、测试和 Compose filesystem 路径；通过 checksum 对比确认移动未改变脚本内容。
3. 在现有数据库副本执行 info/validate/migrate 预演，记录并解决历史校验问题；此阶段不修改生产库。
4. 发布 CI 和 chart 能力，但先以本地 kind/测试集群验证首次安装、无变更升级、正常升级和迁移失败。
5. 备份生产数据库并记录旧 API 镜像、Helm revision、副本数；首次生产发布选择低峰期。
6. 启用 CLI Job 后观察迁移日志和 API readiness；确认稳定后删除 Spring migration Runner 及废弃 values。
7. 回滚仅限已验证兼容的代码/schema 组合；否则按数据库备份恢复方案执行。

## Open Questions

- 各现有环境执行目标版本 `flyway validate` 的实际结果尚未知，需在实施第一阶段确认是否存在 checksum 漂移或缺失迁移。
- 当前生产发布是否接受把“普通迁移自动恢复旧副本、不兼容迁移保持停服”作为显式 workflow 输入；若不接受，则所有迁移失败均保持停服并仅提供人工恢复指引。
