## Context

`AlgorithmProblem` 已拥有题面、判题配置、测试数据、Benchmark 和语言资源限制；考核通过 `AssessmentQuestion.algorithmProblemId` 引用 Problem。现有 `AlgorithmJudgeJob` 的 `questionId`、`assessmentTimeId` 非空，Judge Service 通过考核题解析 Problem，并在正式判题后写 `AssessmentJudgement`。因此练习不能直接复用考核提交应用服务。

前端已有 Monaco、`AlgorithmStatement`、Markdown 和判题结果组件，但考核页面容器耦合考核时间、答案、团队、统计和超时提交。系统已有 PostgreSQL、Redis、RabbitMQ、独立 Judge Service 和隔离沙箱，无需引入新基础设施。

已确认所有登录用户均可练习；公共题即使被进行中或未来考核引用也不屏蔽。运行仅用于调试，正式提交才进入历史。曾经 AC 后学习进度保持通过。练习记录不形成考核引用、不扩大 READY 修改锁；题目改回 PRIVATE 后练习历史也不可访问。没有考核引用时允许删除有练习历史的题目。

## Goals / Non-Goals

**Goals:**

- 建立 BANK + READY 公共题库浏览、题面详情、调试运行、正式练习提交、历史和个人通过进度闭环。
- 共用 Problem 判题资产、任务状态、沙箱、结果比较和用例结果，保持考核与练习判题语义一致。
- 练习业务数据与考核答案、成绩、评判、统计完全隔离。
- 通过独立消息路由、消费者容量、限流和大小限制保护正式考核资源。
- 保证 PRIVATE、非 READY 和已删除题目不能从任何考生练习入口绕过访问。

**Non-Goals:**

- 不增加题解、讨论、排行榜、竞赛、全局通过率、难度、标签、练习分数或服务端草稿。
- 不改变 AssessmentQuestion、AssessmentAnswer、AssessmentJudgement 的归属和考核规则。
- 不为练习提交建立题目版本快照，不承诺题目后续修改后仍能复现历史判题环境。
- 不阻止公共题用于进行中考核，也不限制考生将练习代码用于考核。

## Decisions

### 1. 独立 PracticeSubmission，统一 AlgorithmJudgeJob 执行模型

新增 `AlgorithmPracticeSubmission` 聚合，每次正式提交创建新记录，保存 `userId`、`problemId`、语言、源码快照、任务状态、结果码、通过/总用例数、最大耗时/内存和完成时间。练习不设置分值，也不保存 AssessmentAnswer 或 AssessmentJudgement。

扩展现有 `tb_algorithm_judge_job`：

- `scene`: `ASSESSMENT` / `PRACTICE`。
- `problemId`: 新任务的直接判题资产所有者；历史考核任务通过 question 映射回填。
- `practiceSubmissionId`: 仅正式练习任务关联。
- 考核任务保留 `questionId`、`assessmentTimeId`、可选 `answerId`；练习任务这些字段为空。
- 调试运行不创建 PracticeSubmission，正式练习任务必须关联 submission。
- 数据库 CHECK 保证场景字段组合合法，索引覆盖用户历史、Problem 进度和任务状态。

备选方案是完全独立的练习任务和用例结果表。该方案隔离更强，但会复制状态机、重试、轮询和结果存储，因此不采用。

### 2. 共用执行内核，按场景持久化业务结果

Backend 发布消息时仍只携带 job id；练习使用独立 routing key/queue。Judge Service 消息入口根据路由确定场景，统一加载 job 和 `problemId`，复用：

- 当前测试数据及 OSS 对象加载；
- 已确认语言限制；
- 编译、沙箱执行、输出归一化、结果码和用例结果；
- 任务重试、基础设施异常和 REVIEW_REQUIRED 语义。

考核 FORMAL 任务继续按原答案写 AssessmentJudgement；练习 FORMAL 任务更新对应 PracticeSubmission 汇总。DEFAULT_RUN/CUSTOM_RUN 只写任务和 case result，不写任何提交历史或成绩。练习历史查询仅读取 PracticeSubmission。

### 3. 专用考生应用服务和最小化 DTO

新增 `/api/v1/algorithm-practice` 下的列表、详情、运行、提交、历史、历史详情和任务轮询接口，全部采用 `AccessLevel.AUTHENTICATED` 和全局唯一权限值。不得开放管理端 Controller 给考生。

统一 `PracticeAccessPolicy` 在详情、运行、提交、历史、历史详情及练习任务轮询时重新校验 BANK + READY，而非只依赖列表隐藏。列表在 SQL 层固定过滤 BANK + READY 并分页，返回 `PageDTO`。

详情使用 Problem 内容深拷贝后执行 `sanitizeForUser()`，只返回题面、样例、运行用例所需内容、starterCode 和已确认语言限制；不得返回 generator、标准解、正式 testCases、引用次数、创建人或其他管理字段。若 SQL 投影能提升列表进度查询性能，必须在 Mapper 方法注释中说明层间返回类型例外。

### 4. 通过进度由提交记录派生，不维护易漂移状态表

题目个人状态规则：

- 无正式提交：`NOT_SUBMITTED`。
- 至少一次 AC：`ACCEPTED`，并返回首次 AC 时间。
- 有提交但从未 AC：`ATTEMPTED`。
- 最近提交独立返回其实际 resultCode，不覆盖 ACCEPTED 进度。

使用 `(user_id, problem_id, result_code)` 和时间索引支持列表批量聚合，避免逐题 N+1 查询。只有全部正式用例 AC 才产生 AC；部分通过仍为未通过且不计算练习分数。

### 5. 运行与提交分离，草稿仅存浏览器

运行和提交采用不同端点、命令和权限。历史只包含正式提交。前端按 `userId/problemId/language` 在 localStorage 保存未提交代码；优先恢复本地草稿，其次最近一次正式提交源码，最后使用 starterCode。切换语言不得覆盖另一语言草稿。运行结果面板和正式结果面板共用展示组件，但不共用考核 `judgement` 作为练习结果模型。

### 6. 独立队列容量与滥用保护

保留现有考核队列和消费者配置，新增练习 queue/routing key 和有上限的独立消费者并发，避免练习抢占全部沙箱执行容量。仅拆分队列但不限制总并发不算完成资源隔离。

使用现有 Redis 实现用户级运行/正式提交频率与 in-flight 限制，阈值外部化配置；Backend 校验源码、自定义输入大小和语言。重复点击、超频或超过并发返回明确冲突/限流错误，不入队。队列、DB 和沙箱指标需能区分 ASSESSMENT/PRACTICE。

### 7. 练习可见性与删除级联

练习记录不参与 `AlgorithmProblemRepository.countReferences()`，也不参与 READY 原地修改锁。修改公共题后，历史仅作为当时源码与结果快照，不保存旧题面或资产版本。

题目改 PRIVATE 或离开 READY 后，所有练习查询和执行入口均拒绝访问；原考核详情、提交、任务和成绩不受影响。

删除 Problem 时沿用考核引用保护，并在应用事务中级联删除练习 case results、练习 jobs、PracticeSubmission、判题配置、OSS 资产和 Problem。已完成的练习记录不阻止删除。

为避免消费者与级联删除竞争，删除和新建练习任务都对 Problem 使用同一行锁；存在 PENDING/RUNNING/RETRYING 练习任务时暂时返回冲突，待任务终态后再删除。该“活动任务”限制不是练习历史引用保护。管理端删除确认必须说明练习记录将不可恢复地删除。

### 8. 前端复用展示组件而非整个考核页面

新增独立 `/algorithm-problem` 列表和 `/algorithm-problem/{id}` 练习页及公共导航入口。直接复用 CodeEditor、AlgorithmStatement、MarkdownRenderer；抽取通用判题 case/result 展示，避免在 1000 行考核页面容器中增加大量 practice 分支。练习页自行管理本地草稿、提交历史、运行和正式轮询。

## Risks / Trade-offs

- [公共题可用于考核刷答案] → 这是明确接受的产品行为；管理端 BANK 收录和直接引用处提示公共可练习语义。
- [统一任务表增加场景约束复杂度] → 使用 CHECK、领域工厂、场景专属应用服务和兼容测试，禁止通过可空字段猜测场景。
- [练习流量耗尽 DB/沙箱] → 独立路由、消费者容量、Redis 限流、in-flight 上限和大小校验共同生效。
- [修改未锁定公共题使历史无法复现] → 接受结果快照语义，不引入版本体系；有考核引用时现有 READY 锁仍生效。
- [PRIVATE 后历史立即不可见] → 所有练习查询统一走访问策略，包括已知 submissionId/jobId 的直接访问。
- [删除活动任务产生孤儿结果或重复消费] → Problem 行锁串行化创建/删除，活动练习任务存在时暂缓删除。
- [localStorage 在共享浏览器残留源码] → 按用户隔离键，只存本地代码，不把草稿作为服务端历史；提供清除草稿交互。

## Migration Plan

1. 新增 Flyway 迁移：创建练习提交表，扩展任务场景和 Problem 字段，回填历史任务为 ASSESSMENT，按考核题映射回填 problemId，再添加索引和 CHECK。
2. 先部署可识别两种场景的 Judge Service，再部署 Backend，最后部署 Frontend；新增练习 queue 在启用前端入口前创建。
3. 保留旧考核消息、旧任务查询和旧轮询契约；对迁移前后考核任务分别做运行、提交和结果回归。
4. 迁移前不存在练习数据，无需迁移练习历史。回滚应用前停止练习入口和练习消费者；如需回滚数据库，先物理清理练习数据，再恢复旧任务字段非空约束。Flyway 不提供自动 down migration。

## Open Questions

无。限流数值、消费者并发和源码大小采用可配置运维参数，不阻塞功能设计。
