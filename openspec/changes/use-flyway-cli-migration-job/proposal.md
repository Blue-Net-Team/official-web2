## Why

当前 k3s 发布已经通过 Helm Hook 使用一次性 Job 执行 Flyway，但该 Job 仍启动完整 Spring Boot 上下文，迁移与系统用户、消息模板等业务初始化耦合，并依赖数据库以外的应用配置。与此同时，发布前将旧 API 缩容到零后缺少明确的失败恢复路径，且生产迁移长期关闭校验、允许乱序执行，削弱了 schema 一致性与发布安全性。

## What Changes

- 新增独立的 `src/migration` 目录，将既有 SQL 从 backend classpath 迁移到 `src/migration/db`，作为唯一迁移脚本来源；不新增 Maven 模块或资源 jar。
- 基于官方 Flyway CLI 构建与 API 同一提交、固定 CLI 版本的独立迁移镜像，直接复制 `src/migration/db` 作为不可变镜像内容。
- 将 Helm pre-install/pre-upgrade migration Job 从“启动 Spring Boot 后退出”改为直接执行 Flyway CLI；API 运行容器继续禁用启动时迁移。
- 移除不再需要的生产迁移专用 `FlywayMigrationRunner` 和 Spring `migration` profile 配置，同时保留本地开发及 DB 集成测试现有的 Spring Flyway 能力。
- 为 migration Job 配置独立的镜像、命令和 Flyway 参数，数据库凭据继续引用现有 Kubernetes Secret，不新增明文敏感配置。
- 收紧正常发布的迁移策略：默认执行校验并按版本顺序迁移；历史 checksum 或乱序兼容必须经预演确认后显式处理，不通过长期关闭校验掩盖问题。
- 保留“迁移成功后才更新 API”的发布门禁，并补充迁移失败时旧 API 副本恢复、日志保留和人工回滚约束；数据库恢复与 Helm 代码回滚明确分离。
- 更新 CI/CD、Helm 渲染验证、迁移预演及运维文档，覆盖首次安装、无变更发布、正常升级、迁移失败和回滚场景。

## Capabilities

### New Capabilities

- `database-migration-deployment`: 定义独立 Flyway CLI 镜像、一次性 Kubernetes Job、迁移校验、API 启动门禁、失败恢复和回滚边界。

### Modified Capabilities

- `cicd-helm-deploy`: API 发布链路需同时构建并发布同版本迁移镜像，在 Deployment 更新前等待迁移结果，并在迁移失败时按兼容策略恢复旧 API 服务。

## Impact

- **迁移模块**：新增 `src/migration/Dockerfile`、`.dockerignore` 和 `db/`；迁移全部既有 SQL，不在 backend 保留副本。
- **构建与镜像**：调整 API CI 的变更检测、迁移镜像构建、GHCR/ACR 推送和不可变标签；仅修改 `src/migration` 也必须触发 API 迁移发布链路。
- **Helm**：修改通用 chart 的 migration values 与 Job 模板，使迁移镜像和参数独立于 API 镜像。
- **后端**：删除生产迁移专用 Runner；保留 Flyway 测试依赖及本地/测试 Spring 自动迁移能力，但本地、测试和 Docker Compose 改用可配置 filesystem 路径读取 `src/migration/db`。
- **CI/CD**：修改 API 部署工作流和可复用 Helm 部署工作流，增加迁移结果处理及失败恢复。
- **数据库**：不改变既有迁移脚本语义，不自动执行 `repair` 或修改历史数据；现有环境需先进行只读校验和数据库副本预演。
- **运维**：发布失败不再等价于可安全 `helm rollback`；涉及不兼容 schema 的变更仍需备份、兼容窗口和人工恢复方案。
