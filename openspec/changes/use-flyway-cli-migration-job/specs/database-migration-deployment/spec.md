## ADDED Requirements

### Requirement: 不可变迁移镜像
系统 SHALL 为每次 API 发布提供与 API 同一提交构建的独立 Flyway CLI 迁移镜像。镜像 MUST 固定 Flyway CLI 版本并包含该提交完整的 `src/migration/db` SQL，MUST NOT 使用 `latest`、ConfigMap 动态注入 SQL 或包含 API 应用 jar。Flyway CLI 版本 MUST 与后端 Maven 管理的 Flyway 版本一致；`src/migration` MUST NOT 为共享 SQL 额外引入 Maven 模块或资源 jar。

#### Scenario: 同一版本构建
- **WHEN** CI 构建指定 API 版本
- **THEN** 同时产出带不可变版本标签的 API 镜像与迁移镜像，且迁移镜像包含该提交全部 SQL

#### Scenario: Flyway 版本一致
- **WHEN** 构建迁移镜像
- **THEN** 基础 CLI 版本等于 Maven effective POM 中的 Flyway 版本，而不是浮动标签

### Requirement: 迁移脚本唯一来源
全部版本化 SQL MUST 仅存放于 `src/migration/db`，backend MUST NOT 保留第二份迁移脚本副本。本地 IDE、Docker Compose 和 Java DB 集成测试 SHALL 通过可配置 filesystem 路径读取该目录，且 MUST NOT 依赖固定的单一启动工作目录。

#### Scenario: SQL 移动不改变内容
- **WHEN** 既有 SQL 从 backend 原样移动到 src/migration/db
- **THEN** 文件名、内容与 checksum 保持不变，backend classpath 中不再存在迁移脚本副本

#### Scenario: 不同启动目录读取 SQL
- **WHEN** 开发者从非默认工作目录启动本地后端或测试，并设置 MIGRATION_SQL_PATH
- **THEN** Spring/Java Flyway 从该显式路径读取同一套 SQL，不依赖当前目录恰好为 src/backend

#### Scenario: Compose 读取 SQL
- **WHEN** Docker Compose 启动仍启用 Spring Flyway 的 API 容器
- **THEN** src/migration/db 以只读方式挂载到固定容器路径，并通过 MIGRATION_SQL_PATH 引用

### Requirement: 一次性 CLI 迁移 Job
k3s API 发布 SHALL 使用 Helm pre-install/pre-upgrade Job 直接执行 Flyway CLI `migrate`。Job MUST 仅接收数据库连接和 Flyway 所需配置，MUST NOT 启动 Spring Boot、初始化业务 Runner 或开启 Web 服务，并 MUST 在迁移成功后才允许 API Deployment 更新。

#### Scenario: 正常升级
- **WHEN** 新镜像包含尚未应用的合法迁移
- **THEN** 一次性 Job 应用迁移并成功退出，随后 Helm 才更新 API Deployment

#### Scenario: 无待执行迁移
- **WHEN** 数据库已应用镜像中的全部迁移
- **THEN** Job 不重复应用 SQL、正常成功退出，API 发布继续

#### Scenario: 迁移失败
- **WHEN** Flyway CLI 返回非零退出码或 Job 超时
- **THEN** Helm 发布失败且新 API Deployment 不被更新

### Requirement: 迁移与应用运行隔离
生产及本地 k3s API 容器 MUST 禁用启动时 Flyway，数据库 schema MUST 仅由独立迁移 Job 变更。本地 IDE、Docker Compose 和 DB 集成测试 SHALL 保留现有 Spring Flyway 行为。

#### Scenario: API 多副本启动
- **WHEN** 任一 k3s API Pod 启动或扩容
- **THEN** 该 Pod 不执行 Flyway 迁移

#### Scenario: 本地与测试兼容
- **WHEN** 开发者以现有本地方式启动后端或运行 DBIntegrationTest
- **THEN** Spring Flyway 通过 src/migration/db 的 filesystem 路径建立相同 schema 和种子数据

### Requirement: 迁移校验与顺序
正常发布 MUST 启用 Flyway validate-on-migrate 并禁用 out-of-order，且 SHALL 保持现有 baseline-on-migrate 行为。系统 MUST NOT 在通用 CD 中自动执行 repair、忽略 checksum 或长期关闭校验；历史兼容操作 MUST 显式配置、单独审批并可审计。

#### Scenario: checksum 不一致
- **WHEN** 已应用迁移与镜像 SQL checksum 不一致
- **THEN** 正常发布在修改 schema 前失败，不自动 repair 或忽略错误

#### Scenario: 低版本迁移晚于高版本出现
- **WHEN** 默认顺序策略下检测到需要乱序执行的迁移
- **THEN** 发布失败并提示进行受控兼容处理，而不是直接补跑

### Requirement: 迁移凭据与配置边界
迁移 Job MUST 使用现有 Kubernetes Secret 获取数据库密码，MUST NOT 在镜像、values、渲染日志中写入明文密码，也 MUST NOT 继承 API 的 JWT、对象存储、邮件或 GitHub 等无关敏感配置。

#### Scenario: 渲染迁移 Job
- **WHEN** 使用生产 values 执行 helm template
- **THEN** Job 仅包含数据库与 Flyway 必需环境变量，密码使用 secretKeyRef，且无 Spring migration 参数

### Requirement: 失败可观测性与恢复
迁移成功 Job SHALL 按 Helm Hook 策略清理，失败 Job SHALL 保留并由 CD 输出可诊断日志。API 发布在主动缩容旧版本后 MUST 按 schema 兼容策略处理失败：仅当旧 API 被声明与可能的部分新 schema 兼容时才恢复原副本；不兼容迁移失败后 MUST 保持停服并进入人工恢复流程。

#### Scenario: 向后兼容迁移失败
- **WHEN** 发布声明旧 API 兼容且迁移 Job 失败
- **THEN** CD 输出 Job 诊断信息，并将旧 API 恢复到迁移前副本数

#### Scenario: 不兼容迁移失败
- **WHEN** 发布声明旧 API 不兼容且迁移 Job 失败
- **THEN** CD 不自动启动旧 API，明确提示按备份与人工恢复方案处理

#### Scenario: 缩容未完成
- **WHEN** 旧 API 未在限定时间内缩减到零 Pod
- **THEN** CD 不启动迁移 Job，并将发布标记为失败

### Requirement: 回滚边界
Helm 回滚 SHALL 仅用于恢复兼容的 API/Kubernetes 版本，MUST NOT 被描述或用作数据库回滚。不兼容 schema 或数据受损时 MUST 使用发布前备份及人工恢复方案。

#### Scenario: 新 API 就绪失败且 schema 向后兼容
- **WHEN** 迁移已成功但新 API rollout 失败
- **THEN** 可回滚到旧 API 镜像并保留已提交的新 schema

#### Scenario: 新 API 就绪失败且 schema 不兼容
- **WHEN** 旧 API 无法在新 schema 上运行
- **THEN** 发布流程禁止把 Helm rollback 作为充分恢复措施，并要求执行数据库恢复方案
