## 1. AI Service 推荐能力（测试先行）

- [x] 1.1 在 `src/ai-service/tests/api/test_judge_config_draft.py` 中先补充推荐请求/响应模型、结构化输出、JSON 回退、空白响应拒绝、路由成功/422/502 测试，并保留现有完整草稿四字段必填测试
- [x] 1.2 在 `src/ai-service/api/judge_config_draft.py` 中实现数据范围推荐请求与响应 Schema、保守推荐提示词及生成器，复用现有模型输出解析和校验保护
- [x] 1.3 注册 `POST /judge-config-drafts/constraints` 路由及依赖注入，确保推荐阶段只返回非空 `constraints`，不生成其他判题配置
- [x] 1.4 运行 AI Service 目标测试及完整测试，确认新增能力和既有完整草稿契约均通过

## 2. Frontend 契约与条件分支

- [x] 2.1 在 `assessment.dto.ts` 和 `admin-judge-problem-config.service.ts` 中增加推荐请求/响应 DTO 与带超时保护的 `recommendConstraints` 直连方法，保持现有 `generateDraft` 契约不变
- [x] 2.2 调整 `judgeConfigDraft.ts` 的来源字段检查，使入口只强制题干、输入说明和输出说明，同时保留完整生成所需的非空数据范围校验，并扩展 `judgeConfigDraft.type-test.ts` 覆盖新增类型
- [x] 2.3 重构 `QuestionDrawer.tsx` 的 AI 补全入口：范围非空时直接完整生成；范围为空白时先推荐；保留已有目标内容的覆盖确认和两阶段防重复提交状态
- [x] 2.4 为推荐与生成请求增加操作失效保护，确保抽屉关闭、题目切换或新操作开始后，迟到响应不会修改当前表单

## 3. 推荐范围确认 Modal 与两阶段回填

- [x] 3.1 在 `QuestionDrawer.tsx` 中实现受控推荐范围 Modal，支持 Markdown 原文编辑、空白禁止确认、“确认并生成配置”和确认前取消且不回填的行为
- [x] 3.2 在确认时先将 Modal 最终文本写入 `constraints`，再用该确切值调用完整草稿接口；第二阶段显示加载并禁止范围编辑和重复确认
- [x] 3.3 保持完整草稿四类目标字段的原子回填，确保标准解、语言模板、Benchmark 参数、资源限制及其他非目标字段不变，且不自动保存或发布测试数据生成任务
- [x] 3.4 实现分阶段失败语义：推荐失败不修改表单；完整生成失败保留已确认范围且不回填部分草稿；非空范围重试不再次推荐

## 4. 验证与端到端验收

- [x] 4.1 对 Frontend 变更执行 Prettier/ESLint 检查和 `pnpm exec tsc --noEmit`，修复本次变更引入的问题
- [x] 4.2 检查 3000 端口并复用已有 Frontend 服务；按本地运行方式重建并启动 AI Service，确认推荐与完整草稿路由可访问，不重复启动已有前端
- [x] 4.3 使用 Playwright 对 AI 路由进行可控 Mock，验证新增算法题空范围推荐、编辑后确认、两请求范围一致和成功回填完整链路
- [x] 4.4 使用 Playwright 验证已有范围直接生成、基础字段缺失不请求、取消 Modal 不变、推荐失败不变、第二阶段失败保留范围、无效草稿原子拒绝及防重复提交
- [x] 4.5 在编辑已有算法题场景验证当前未保存题面会被使用，重新打开或切换题目后迟到响应不会污染表单，并检查浏览器控制台无本次变更相关错误
