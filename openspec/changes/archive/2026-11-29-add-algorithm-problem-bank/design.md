## Context

现有 `tb_assessment_question` 是统一考核题表，承载单选题、多选题、文件上传题和算法题；答案、判题任务、评判和统计均通过 `question_id` 关联考核题。算法题的 `AlgorithmContent`、`JudgeProblemConfig`、标准解、测试数据与语言限制也都直接归属于考核题，导致完整算法题无法跨考核复用。

本变更引入 `AlgorithmProblem` 作为算法题内容与判题资产的唯一所有者，同时保留 `AssessmentQuestion` 的统一考核语义。Backend 继续负责配置、作答与任务编排，独立 Judge Service 继续负责生成、Benchmark 和沙箱判题，RabbitMQ 消息仍只传任务 ID，判题对象仍使用独立 bucket。

关键约束：遵循 DDD 分层、Repository 返回 `Optional`/聚合、分页返回 `PageDTO`、响应使用 `ResponseMessage`、权限值全局唯一、数据库不使用物理外键或软删除；非算法题和现有考核运行数据必须保持兼容。

## Goals / Non-Goals

**Goals:**

- 建立独立、完整、可判题的 `AlgorithmProblem` 聚合，公共题库与考核私有题共用同一模型和生命周期。
- 允许多个算法 `AssessmentQuestion` 直接引用同一道 `READY` 题并复用测试数据、Benchmark 与语言限制。
- 支持考核内新建、基于已有题派生及跨考核克隆；派生题独立重新生成和测速。
- 保持所有题型的统一考核题、答案、任务、成绩与统计链路。
- 将现有算法题无损转换为默认私有题，不要求搬迁已有 OSS 对象。

**Non-Goals:**

- 不实现成员刷题、练习提交列表、题解、讨论、排行榜或比赛。
- 不引入独立的题目发布状态、版本表或跨版本合并能力。
- 不支持修改一道已引用 `READY` 题并实时同步到所有考核。
- 不改变非算法题的内容存储、CRUD、作答和评分方式。
- 不更换 Judge Service、消息队列、沙箱或对象存储技术。

## Decisions

### 1. 统一考题表保留，算法内容归一抽到 AlgorithmProblem

采用以下关系：

```text
AssessmentTime 1 ── N AssessmentQuestion N ── 1 AlgorithmProblem
                            │                         │
                            │                         1 ── 1 JudgeProblemConfig
                            │                         │
                            │                         ├─ StandardSolution
                            │                         ├─ TestcaseConfig / TestCase
                            │                         └─ LanguageLimit
                            │
                            ├─ AssessmentAnswer
                            ├─ AlgorithmJudgeJob
                            └─ AssessmentJudgement
```

`AssessmentQuestion` 新增可空 `algorithmProblemId`。非算法题继续使用自己的 `title/content/attachmentId`；算法题的标题与 `AlgorithmContent` 以关联 `AlgorithmProblem` 为唯一权威来源，应用层组合考核元数据和算法内容返回现有 DTO 形状。

所有算法题，包括考核内新建题，都创建 `AlgorithmProblem`，避免“部分配置挂 questionId、部分挂 problemId”的双轨模型。算法题旧 `title/content` 列仅为迁移回滚保留，不被新逻辑读取或同步。

备选方案是考题继续保存算法内容快照，但会造成题面与判题资产两份真相，也无法满足直接复用，故不采用。

### 2. AlgorithmProblem 以范围区分公共与私有，不增加发布状态

`scope` 仅取 `BANK` 或 `PRIVATE`：

- `BANK`：出现在公共题库，可被有出题权限的管理员选择。
- `PRIVATE`：不出现在公共题库，通过所属考核或创建人管理入口访问。
- `sourceProblemId`：派生来源，仅用于追溯，不形成内容同步。
- 收录或取消收录只改变范围，不改变判题状态，也不触发资产生成。

判题生命周期完全沿用 `JudgeProblemConfig.status`。没有配置记录时，管理端按 `DRAFT` 展示；只有 `READY` 可被新的直接引用创建操作选择。考核内新建的关联题在 `DRAFT/FAILED` 等状态仍可编辑和重试。

### 3. 直接引用复用资产，派生操作复制源配置

创建算法考核题分为三种应用层命令：

- `REFERENCE`：校验目标题为 `READY`，只创建 `AssessmentQuestion` 关联。
- `NEW`：创建新的 `AlgorithmProblem` 和关联考核题，初始为草稿。
- `FORK`：深拷贝来源题的题面和判题源配置，创建新 `AlgorithmProblem`、新配置 ID 和关联考核题，状态为 `DRAFT`。

`FORK` 复制 Generator/标准解源码、主标准解、测试用例生成参数和 Benchmark 参数，但不复制生成的测试用例、Benchmark 结果或已确认限制，也不自动触发生成。新源码对象写入新题自己的命名空间。

跨考核克隆保留现有 UI 与权限策略；对算法题内部使用 `FORK`，对非算法题继续现有深拷贝。候选答案、成绩、评论、统计、会话和团队数据永不复制。

### 4. READY 引用后锁定，非 READY 新建流程可继续配置

`AlgorithmProblem` 同时满足“存在考核引用”和“配置为 `READY`”后，其标题、题面、判题源配置、生成任务、测速结果与语言限制均不可原地修改；UI 提供“基于此题新建”。

仅修改 `scope` 不受此限制。已被引用的题不可物理删除；未引用题删除时必须清理其拥有的判题对象。

被引用的非 `READY` 题允许按现有状态机继续配置和失败重试，因为它只能来自考核内新建/派生流程，不能被其他考核直接选择。引用检查与状态变更置于事务中，并对 Problem 行加锁，避免“检查无引用后立即被引用”与 READY 编辑之间的竞态。

备选方案是全部引用状态一律锁定，但会使考核内新建题无法完成首次配置；版本表则可缓解锁定但超出首版范围。

### 5. 判题归属改为 problemId，作答归属仍为 questionId

以下判题表中的 `question_id` 统一迁移为 `problem_id`：

- `tb_judge_problem_config`
- `tb_judge_standard_solution`
- `tb_judge_test_case`
- `tb_judge_language_limit`

`tb_judge_testcase_config` 继续通过 `config_id` 归属。`AlgorithmJudgeJob.questionId`、`assessmentTimeId`、`answerId` 和 `AssessmentAnswer.questionId` 保持不变。

Backend 校验候选运行/提交时，先读取考核题并解析 Problem，再校验 `AlgorithmContent`、支持语言和该 Problem 的已确认限制。Judge Service 的查询通过 `job.question_id → assessment_question.algorithm_problem_id` 解析 Problem 后加载当前配置和测试资产。其他题型的统计查询继续使用统一考题表。

### 6. 新资产使用 Problem 命名空间，旧对象键保持有效

新写入对象采用：

```text
problems/{problemId}/current/generator/...
problems/{problemId}/current/standard/...
problems/{problemId}/current/manifest/...
problems/{problemId}/current/testcases/...
```

现有数据转换只更新数据库所有者，不批量搬迁对象；已有 `questions/{legacyQuestionId}/current/...` 对象键原样保留并可继续读取。存储删除与派生逻辑优先使用数据库记录的实际对象键，不再假设所有旧对象都符合新前缀；派生时始终写入新 Problem 命名空间。

该方案避免 Flyway 与外部 OSS 的非原子搬迁。代价是存储中同时存在历史与新两种键形态，因此对象键必须被视为持久化数据而非可重新计算的地址。

### 7. 题库与考题编辑器复用同一 Problem 配置能力

Backend 以 `problemId` 为核心提供题库 CRUD、判题配置、生成任务和语言限制服务。为减少前端和调用方破坏，可保留现有 `/admin/judge/questions/{questionId}/...` 适配入口，由应用层校验算法题后解析 `problemId`；新增 `/admin/judge/problems/{problemId}/...` 供题库直接使用。

前端抽取共享算法题编辑区，但保留考核元数据表单与题库管理表单各自的职责：

- 题库页面：范围、标题、内容、配置状态、引用情况、编辑/派生/收录。
- 考核 Drawer：题号、分值、来源模式、选择题弹窗及共享算法编辑器。
- 已引用 READY 题显示来源与只读原因；派生按钮创建独立草稿。

题库与选择器均使用后端分页，返回 `PageDTO`；选择器只返回 `READY` 的 `BANK` 题。管理 API 使用 `ResponseMessage`，权限标识全局唯一。

### 8. 现有算法题逐条转换为私有 Problem

Flyway 数据迁移为每条 `question_type = 'ALGORITHM'` 的 `AssessmentQuestion` 创建一个独立 `AlgorithmProblem`，复制标题和完整算法 JSON，`scope = PRIVATE`，并回填 `algorithm_problem_id`。随后把相关判题表的所有者 ID 从旧考核题 ID 改为新 Problem ID。

不自动合并内容相同的题，不自动收录公共题库，不修改答案、任务、评判、评论或统计。不同历史考核中的相同题仍保持独立，避免意外共享。

## Risks / Trade-offs

- [算法题内容解析遗漏导致列表或考生详情为空] → 为管理端、考生端、统计和判题分别增加关联解析测试；非算法题建立回归测试。
- [READY 引用题被异步任务或并发请求修改] → Problem 行锁、引用与状态双重校验；生成和限制确认服务统一执行同一领域策略。
- [历史 OSS 键与新 Problem 前缀不一致导致误删或读取失败] → 保留并测试旧键，按记录键读取/删除；使用 MinIO 集成测试覆盖迁移数据与派生数据。
- [Flyway 所有者迁移错配判题配置] → 通过临时映射表或明确 SQL 映射一一转换，迁移后校验每个算法考题都有 Problem、每个配置都有唯一所有者；在备份上预演。
- [Backend 与 Judge Service 版本短暂不一致] → 同一发布批次部署，先完成数据库备份；保留旧 question 配置 API 适配，发布前执行联合集成测试。
- [派生失败留下半份配置或对象] → 数据库事务回滚，失败时清理新 Problem 命名空间，来源题始终只读。
- [公共题库收录范围误操作] → 范围变更独立授权和确认，不影响 READY 状态与引用；引用列表展示实际使用考核。
- [锁定的 READY 题无法修正小错别字] → 这是保证历史一致性的明确取舍；通过派生新题修正并在后续考核使用，首版不做原地修订。

## Migration Plan

1. 备份 PostgreSQL，并记录 judge bucket 当前对象清单；在测试数据上预演迁移和回滚。
2. 部署包含新表、关联字段、判题所有者字段及现有算法题转换的 Flyway migration；不删除旧算法 `title/content`，不移动 OSS 对象。
3. 同批部署支持 Problem 解析的 Backend 与 Judge Service，再部署前端；启动时确认权限扫描无重复。
4. 执行迁移校验：算法考题关联完整、非算法题关联为空、判题配置数量一致、历史答案/成绩数量一致、旧测试对象可读取。
5. 验证公共题库新建到 READY、两场考核直接复用、派生重新生成、历史考核运行/提交与统计的完整链路。
6. 回滚时停止新版本服务并恢复数据库备份和上一批服务版本；迁移过程不删除旧对象，因此对象存储无需回滚。迁移后的新增数据须按备份恢复策略处理，不承诺无停机无损回滚。

## Open Questions

无阻塞问题。难度、标签等题库运营字段不进入首版；后续可在不改变 Problem/AssessmentQuestion 边界的情况下扩展。
