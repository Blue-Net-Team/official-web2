## 1. 领域契约与测试先行

- [x] 1.1 为 `AlgorithmProblem` 编写领域单元测试，覆盖 PRIVATE/BANK 范围、完整算法内容校验、无配置时 DRAFT 展示、来源追溯和派生后的独立性
- [x] 1.2 为 READY 引用锁定策略编写领域单元测试，覆盖内容更新、判题配置更新、生成、资源限制确认、范围变更、删除保护及非 READY 草稿/失败重试
- [x] 1.3 为 `AssessmentQuestion` 编写领域单元测试，验证四种题型继续共存、算法题必须关联 Problem、非算法题不得关联 Problem、考核元数据与算法内容职责分离
- [x] 1.4 实现 `AlgorithmProblem`、范围枚举、创建/更新/派生行为、锁定策略和 Repository 接口，并扩展 `AssessmentQuestion.algorithmProblemId` 使领域测试通过
- [x] 1.5 更新架构与领域约束测试，确认新增代码符合 DDD 分层且未把对象存储、Mapper 或 Controller 依赖引入领域层

## 2. 数据库迁移与基础设施

- [x] 2.1 编写数据库迁移集成测试，构造算法题、非算法题、判题配置、标准解、测试数据、语言限制、答案、任务和评判的迁移前数据并固定迁移后数量、ID 与对象键断言
- [x] 2.2 新增 Flyway migration：创建 `tb_algorithm_problem` 和必要索引，给 `tb_assessment_question` 增加 `algorithm_problem_id`，将判题相关表的 question 所有者字段迁移为 problem 所有者字段，不创建物理外键或软删除字段
- [x] 2.3 在 migration 中逐条把现有算法考核题转换为 PRIVATE Problem、回填关联并迁移判题所有者，保留旧算法 title/content 和全部 OSS 对象键，不修改任何考生运行数据
- [x] 2.4 实现 AlgorithmProblem 的 DO、Mapper/XML、RepositoryImpl 和转换器，支持行锁、分页筛选、引用查询/计数及 Optional 聚合返回，并运行迁移与 Repository 集成测试
- [x] 2.5 调整 AssessmentQuestion、JudgeProblemConfig、StandardSolution、TestCase、LanguageLimit 的 DO、Mapper、XML、RepositoryImpl 与转换器以使用 problemId 和关联解析，保持统一响应和分页约定

## 3. 题库与考核应用服务

- [x] 3.1 编写 AlgorithmProblem 应用服务测试，覆盖题库分页、标题/状态筛选、详情、创建、编辑、收录/取消收录、引用列表及未引用删除后的资产清理
- [x] 3.2 实现 AlgorithmProblem 应用服务和 DTO/Result，完成题库 CRUD、范围管理、状态聚合与引用情况查询，并通过服务单元测试
- [x] 3.3 编写考核算法题 REFERENCE/NEW/FORK 创建测试，验证仅 READY BANK 题可直接选择、直接引用不复制资产、新建默认 PRIVATE、派生记录 sourceProblemId 并复制源配置为 DRAFT
- [x] 3.4 实现三种考核算法题创建模式及事务编排，保持题号唯一、考核方向权限、其他题型创建行为和非 READY 关联题后续配置能力
- [x] 3.5 编写 READY 引用并发与更新/删除测试，验证 Problem 行锁避免引用和修改竞态，删除一个考核引用不会删除共享 Problem 或资产
- [x] 3.6 改编考核题查询、详情、更新和删除应用服务，组合考核元数据与 Problem 内容，保持现有 AssessmentQuestionDTO 形状及非算法题行为
- [x] 3.7 改编跨考核克隆测试与实现，使算法题克隆派生 PRIVATE Problem 和新 DRAFT 配置，不复制生成数据/限制/答案成绩，并保留原方向策略和非算法题深拷贝

## 4. 判题配置、存储与 Judge Service

- [x] 4.1 改编判题配置应用服务测试，使配置、生成任务、Benchmark 状态和资源限制均按 problemId 工作，并验证 READY 引用题只读、DRAFT/FAILED 关联题可继续配置
- [x] 4.2 实现 problemId 维度的判题配置与资源限制应用服务，统一执行 READY 引用锁定策略，并保留“判题内容未变化则不回退状态”的现有规则
- [x] 4.3 编写 MinIO/OSS 存储集成测试，覆盖新 `problems/{problemId}/current/` 命名空间、旧 `questions/{questionId}/current/` 持久化键读取、派生源码复制隔离及按实际对象键清理
- [x] 4.4 调整 Backend 与 Judge Service 的资产生成、Manifest、Generator、标准解和测试用例读写路径，确保旧对象无需搬迁且派生失败只清理新 Problem 资产
- [x] 4.5 编写 Backend 算法运行/提交测试，验证由 judgeJob.questionId 解析 AlgorithmProblem、语言和确认限制校验、考核时间规则以及答案/任务仍归属 AssessmentQuestion
- [x] 4.6 实现 Backend 运行、正式提交、轮询和评判查询的 Problem 解析，保持现有 API 请求响应与候选失败用例可见性规则
- [x] 4.7 编写 Judge Service 联合集成测试，验证两道考核题引用同一 READY Problem 时复用相同测试数据与限制、分别生成任务结果和评判，并验证迁移题旧 OSS 键可判题
- [x] 4.8 调整 Judge Service 元数据 Mapper/Repository 与生成、Benchmark、正式判题工作流，通过考核题解析 problemId 后读取当前配置和资产

## 5. Controller 与集成测试

- [x] 5.1 编写题库管理 Controller 集成测试，覆盖 CRUD、派生、范围、引用列表、分页 PageDTO、ResponseMessage、参数校验、唯一权限标识及无权限拒绝
- [x] 5.2 实现 AlgorithmProblem 管理 Controller、请求/响应 DTO 和 Converter，并确保 PermissionScanner 启动扫描通过
- [x] 5.3 编写并新增 `/api/v1/admin/judge/problems/{problemId}/... 配置、生成任务和语言限制接口测试，同时验证现有 `/api/v1/admin/judge/questions/{questionId}/...` 适配入口解析到 Problem
- [x] 5.4 实现 Problem 判题管理 Controller 与 Question 适配 Controller，复用应用服务且不重复权限值或业务规则
- [x] 5.5 完成考核题 Controller 集成测试，覆盖三种算法创建模式、其他三种题型 CRUD、跨考核克隆、考生详情、运行提交轮询、答案与统计兼容性

## 6. 前端题库与考核对接

- [x] 6.1 新增 AlgorithmProblem、范围、状态、引用情况和创建模式 TypeScript 类型及 API services，复用统一响应与 PageDTO 类型并更新判题配置 service 的 Problem 入口
- [x] 6.2 从 QuestionDrawer 抽取可复用的算法题面、判题配置和资源限制编辑区，保持 Markdown/LaTeX 预览、AI 用例草稿、Monaco、自测和 Benchmark 交互不变
- [x] 6.3 实现管理端算法题库页面，提供分页、关键字/状态筛选、创建、编辑、预览、派生、收录/取消收录、删除确认和引用情况展示，并接入菜单及权限控制
- [x] 6.4 扩展考核新增算法题交互，支持直接引用 READY BANK 题、完全新建、基于已有题修改及默认不勾选的“同时收录到公共题库”选项
- [x] 6.5 扩展考核编辑和跨考核克隆交互：READY 引用题仅允许修改题号/分值并显示只读原因和派生入口，非 READY 新建题可继续完整配置
- [x] 6.6 添加前端类型测试和组件测试，覆盖 Problem service、三种来源模式、READY 只读、PRIVATE 不进入公共列表及非算法题 Drawer 回归，并执行 lint/typecheck

## 7. 文档与迁移校验

- [x] 7.1 更新数据库设计、算法判题指南和考核使用手册，说明 Problem/Question 边界、资产生命周期、READY 锁定、派生规则和题库操作流程
- [x] 7.2 更新环境或部署文档中的同批发布、数据库备份、迁移校验与回滚说明，明确历史 OSS 对象不搬迁及 Backend/Judge Service 版本一致性要求
- [x] 7.3 在迁移测试库执行 Flyway 前后校验，确认算法关联完整、非算法关联为空、配置数量与状态一致、答案/成绩/任务数量不变、旧对象键未改写

## 8. 构建与端到端验收

- [x] 8.1 运行 Backend 与 Judge Service 的单元、架构、Repository 和集成测试，执行 Maven clean compile package 并修复全部回归
- [x] 8.2 检查前端 3000 端口占用并遵守现有服务约束，执行允许的前端测试、lint、typecheck 和构建检查
- [x] 8.3 构建并运行更新后的 Backend/Judge Service Docker 镜像，启动 compose 基础设施，确认数据库 migration、RabbitMQ、MinIO/OSS 和权限扫描正常
- [x] 8.4 使用 Playwright 验证题库新建到 READY、公共收录、两场考核直接复用且不重新生成、基于已有题派生、READY 锁定和跨考核克隆完整链路
- [x] 8.5 使用 Playwright 与判题结果验证两个引用考核的独立作答/成绩、迁移历史题查看与判题、非算法题 CRUD 和考生作答回归，并记录验收结果
