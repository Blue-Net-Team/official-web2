## MODIFIED Requirements

### Requirement: Push-to-deploy 链路
代码推送（或 release 发布）MUST 触发 GitHub Actions 自动完成：构建镜像 → 推送镜像仓库 → `helm upgrade --install` 更新集群 → `kubectl rollout status` 等待就绪。整个链路 MUST NOT 包含 SSH 登录任何服务器的步骤。API 发布 MUST 在同一链路中构建并推送同提交的独立 Flyway CLI 迁移镜像，向 Helm 分别注入 API 与 migration 不可变镜像版本，并在 Deployment 更新前等待一次性迁移 Job 成功。API 变更检测 MUST 同时覆盖 `src/backend/**` 与 `src/migration/**`，确保仅修改 SQL 也会执行迁移构建和发布。

#### Scenario: 自动发布
- **WHEN** 开发者推送指定分支
- **THEN** workflow 成功结束，集群内对应服务更新为新版本，全程无 SSH 步骤

#### Scenario: 仅修改迁移 SQL
- **WHEN** 提交仅修改 src/migration/db 中的 SQL
- **THEN** API 测试、API/迁移镜像构建和 Helm 发布链路仍被触发

#### Scenario: API 迁移门禁
- **WHEN** API 新版本包含数据库迁移
- **THEN** CI 已推送同版本迁移镜像，Helm pre-upgrade Job 成功完成后才更新 API Deployment

#### Scenario: API 迁移失败
- **WHEN** API 迁移 Job 失败或超时
- **THEN** workflow 失败、新 API 不进入 rollout，并输出迁移 Job 诊断信息

### Requirement: 回滚能力
任一服务 MUST 支持 `helm rollback <release> <revision>` 回滚至上一版本且回滚后服务健康。涉及数据库迁移的 API 回滚 MUST 先确认旧 API 与当前 schema 兼容；Helm 回滚 MUST NOT 被用于或宣称为数据库结构/数据回滚，不兼容场景 MUST 执行单独的数据库恢复流程。

#### Scenario: 回滚成功
- **WHEN** 新版本异常且旧 API 与当前 schema 兼容，并执行 helm rollback
- **THEN** Pod 恢复至上一镜像版本，服务健康检查通过

#### Scenario: 数据库不兼容时禁止直接回滚
- **WHEN** 新版本异常且旧 API 与当前 schema 不兼容
- **THEN** 发布流程提示停止写入并执行数据库恢复，而不是仅执行 helm rollback 后宣布恢复完成
