## 1. 领域模型与测试契约

- [x] 1.1 为 AlgorithmPracticeSubmission 编写领域单元测试并实现创建、判题状态、结果汇总和完成时间行为，验证每次正式提交独立、不计分
- [x] 1.2 扩展 AlgorithmJudgeJob 的 ASSESSMENT/PRACTICE 场景、problemId 和 practiceSubmissionId 工厂与校验，先覆盖两种场景及非法字段组合测试
- [x] 1.3 实现 PracticeAccessPolicy 与个人进度纯领域逻辑测试，覆盖 BANK+READY、PRIVATE 历史隐藏、NOT_SUBMITTED/ATTEMPTED/ACCEPTED 和 AC 后失败
- [x] 1.4 扩展 DDD/ArchUnit 测试，约束练习实体、Repository、应用服务和 Controller 分层，禁止练习聚合依赖考核答案或评判实体

## 2. 数据库迁移与基础设施

- [x] 2.1 新增 Flyway 迁移，创建练习提交表，扩展判题任务场景字段并回填历史 ASSESSMENT/problemId，添加 CHECK、索引和必要注释
- [x] 2.2 编写迁移集成测试，覆盖历史运行/正式考核任务回填、合法练习任务、非法场景组合、索引查询及重复迁移约束
- [x] 2.3 实现 PracticeSubmission DO、Mapper、Converter、Repository 和集成测试，支持独立提交、状态更新、个人分页历史、详情和级联删除
- [x] 2.4 扩展 AlgorithmJudgeJob 与 CaseResult 的 DO/Mapper/Repository，支持两种场景、按 Problem 查询活动练习任务和按任务集合清理结果
- [x] 2.5 实现 BANK+READY SQL 分页、标题/语言筛选、批量个人最新提交/首次 AC 聚合和 confirmed limits 查询，验证无 N+1 且 PageDTO 元数据准确

## 3. Backend 练习应用服务

- [x] 3.1 以应用服务集成测试先行实现题库列表和详情，验证所有登录角色、SQL 可见性、脱敏深拷贝、语言限制及管理字段不泄露
- [x] 3.2 以测试先行实现 DEFAULT_RUN/CUSTOM_RUN 调试运行，复用 Problem 内容和任务状态，拒绝 FORMAL，不创建提交历史或考核记录
- [x] 3.3 以测试先行实现正式练习提交，验证语言/confirmed limit、独立源码快照、PRACTICE FORMAL 任务、练习路由发布及每次提交不覆盖历史
- [x] 3.4 实现个人历史、提交详情和练习任务轮询，覆盖仅本人可见、调试记录排除、失败用例展示及 PRIVATE/非 READY 后所有直接 ID 访问被拒绝
- [x] 3.5 使用现有 Redis 实现可配置的频率、in-flight、源码和自定义输入大小保护，编写超限不入队、不同用户隔离及配置边界测试
- [x] 3.6 扩展 Problem 删除应用编排和集成测试，保持考核引用保护，级联清理终态练习记录，Problem 行锁串行化创建/删除并暂拒活动任务删除

## 4. Backend API、权限与消息配置

- [x] 4.1 新增练习 DTO、Converter 和 `/api/v1/algorithm-practice` Controller，统一 ResponseMessage/PageDTO 并为每个接口配置全局唯一 AUTHENTICATED 权限
- [x] 4.2 完成 Controller 集成测试，覆盖匿名 401、跨用户 403、无效参数、列表/详情/运行/提交/历史/轮询响应及既有 algorithm-judge 契约兼容
- [x] 4.3 配置独立练习 RabbitMQ exchange/routing key/queue 和 Backend publisher，添加消息契约测试，确保消息只含 jobId 且考核路由保持不变
- [x] 4.4 补充场景感知的队列、任务和执行指标，验证 ASSESSMENT/PRACTICE 可区分且不泄露源码或用例内容

## 5. Judge Service 共用判题执行

- [x] 5.1 重构并测试 Judge Service 任务加载，以显式 scene 和直接 problemId 解析资产，兼容迁移前历史考核任务，禁止通过可空字段猜测场景
- [x] 5.2 抽取并复用运行/正式执行内核，单元验证两种场景具有一致编译、沙箱、输出比较、资源限制、重试和 REVIEW_REQUIRED 行为
- [x] 5.3 实现 PRACTICE FORMAL 结果汇总写入 PracticeSubmission，测试 AC/部分通过/WA/TLE/MLE/RE/CE，不断言或写入任何 AssessmentAnswer/AssessmentJudgement
- [x] 5.4 完成考核与练习共享同一 Problem OSS 资产的集成测试，验证任务、case result、练习提交和考核评判各自隔离
- [x] 5.5 配置练习独立消费者及有上限的并发/prefetch，保留考核消费者容量，并通过集成测试验证路由、背压和活动任务终态语义

## 6. Frontend 题库与练习工作台

- [x] 6.1 新增练习 DTO、API service 和 TypeScript 契约测试，复用通用语言/结果类型并将练习 summary 与考核 judgement 分离
- [x] 6.2 抽取可复用的判题状态和用例结果展示组件，保持考核页面视觉与行为不变，并复用 CodeEditor、AlgorithmStatement、MarkdownRenderer
- [x] 6.3 实现公共导航“算法题库”和题库列表，覆盖所有登录角色、移动端、匿名跳转、搜索、语言筛选、分页及个人进度/最近结果
- [x] 6.4 实现练习详情和代码工作台，包括安全题面、confirmed limits、语言切换、默认/自定义运行、运行结果和 PRIVATE/非 READY 错误态
- [x] 6.5 实现按用户/题目/语言的 localStorage 草稿、最近提交/starterCode 回退和清除草稿，测试多语言互不覆盖及运行不进入历史
- [x] 6.6 实现正式提交、独立轮询、历史分页、源码/结果详情和永久 ACCEPTED 状态，处理限流、重复点击、跨用户及题目下架反馈
- [x] 6.7 在 BANK 收录和考核直接引用处展示公共可练习提示，在删除确认中说明练习记录级联物理删除及活动任务冲突

## 7. 文档与完整验证

- [x] 7.1 更新数据库设计、算法判题指南、考核使用手册和运维配置，说明练习边界、队列容量、限流参数、可见性和删除级联
- [x] 7.2 执行 Backend 与 Judge Service 全量测试、前端 TypeScript/ESLint/Prettier 和 OpenSpec strict 校验，修复所有回归
- [x] 7.3 编译打包并构建 Backend、Judge Service、Frontend 镜像，仅在确认的本地 docker-desktop 集群部署，保留数据库和中间件
- [ ] 7.4 使用 Playwright 完成登录用户题库浏览、脱敏详情、两种调试、重复正式提交、AC 后失败进度、历史/源码、跨用户拒绝及 PRIVATE 隐藏端到端验证
- [ ] 7.5 验证练习与进行中考核可并行且答案/成绩隔离、练习突发不抢占考核容量、有考核引用禁止删除及无引用练习数据级联删除
