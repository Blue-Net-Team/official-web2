## MODIFIED Requirements

### Requirement: 新增考题
管理员 SHALL 能通过 Drawer 表单新增考题，表单根据题型动态渲染不同的内容编辑区域；算法题 SHALL 提供从题库直接引用、完全新建和基于已有题修改三种来源模式。

#### Scenario: 打开新增抽屉
- **WHEN** 管理员点击"新增考题"按钮
- **THEN** 打开 Drawer，表单包含：题号、题型选择、标题、分值、附件上传、题型对应的内容编辑区

#### Scenario: 选择算法题来源模式
- **WHEN** 管理员选择题型为"算法题"
- **THEN** 页面 SHALL 显示直接引用、完全新建、基于已有题修改三种入口，并在新建或修改模式提供"同时收录到公共题库"选项且默认不勾选

#### Scenario: 从题库直接引用
- **WHEN** 管理员选择直接引用并从只包含 `READY` 公共题的选择器中确认一道题
- **THEN** 页面 SHALL 显示该题只读预览，提交后仅创建考核题关联，不发起测试数据生成或测速

#### Scenario: 基于已有题修改
- **WHEN** 管理员选择基于已有题修改并确认来源题
- **THEN** 页面 SHALL 以来源题内容预填共享算法编辑器，保存后创建独立草稿题并允许重新生成和测速

#### Scenario: 文件上传题型表单
- **WHEN** 管理员选择题型为"文件上传"
- **THEN** 内容编辑区仅显示一个 TextArea 用于输入题干

#### Scenario: 单选题题型表单
- **WHEN** 管理员选择题型为"单选题"
- **THEN** 内容编辑区显示：题干 TextArea、选项列表（Form.List 动态增删）、每个选项前有 Radio 按钮选择正确答案

#### Scenario: 多选题题型表单
- **WHEN** 管理员选择题型为"多选题"
- **THEN** 内容编辑区显示：题干 TextArea、选项列表（Form.List 动态增删）、每个选项前有 Checkbox 选择正确答案

#### Scenario: 算法题型表单
- **WHEN** 管理员选择算法题的完全新建或基于已有题修改模式
- **THEN** 内容编辑区显示共享算法题面编辑、判题配置和资源限制能力，而不是只在考核题表保存算法 JSON

#### Scenario: 提交新增考题
- **WHEN** 管理员填写完表单并点击"创建"
- **THEN** 系统按所选来源模式调用对应管理 API，成功后关闭 Drawer 并刷新列表

#### Scenario: 表单校验失败
- **WHEN** 管理员提交时缺少必填字段
- **THEN** 表单显示校验错误提示，不发送请求

### Requirement: 编辑考题
管理员 SHALL 能通过 Drawer 编辑已有考题，表单预填充现有数据；算法题的编辑权限 SHALL 遵循关联 AlgorithmProblem 的 READY 引用锁定规则。

#### Scenario: 打开编辑抽屉
- **WHEN** 管理员点击考题的编辑按钮
- **THEN** 打开 Drawer，表单预填充该考题的现有数据，内容编辑区根据题型自动渲染，算法内容从关联 AlgorithmProblem 加载

#### Scenario: 编辑已引用 READY 算法题
- **WHEN** 管理员打开引用已锁定 AlgorithmProblem 的算法考题
- **THEN** 页面 SHALL 允许编辑考核自有的题号和分值，但将题面与判题配置展示为只读并提供"基于此题新建"入口

#### Scenario: 编辑新建草稿算法题
- **WHEN** 管理员打开一个尚未 READY 的新建或派生算法考题
- **THEN** 页面 SHALL 允许继续编辑题面、生成测试数据、测速和确认资源限制

#### Scenario: 提交编辑考题
- **WHEN** 管理员修改字段后点击"保存"
- **THEN** 系统调用对应考核元数据或 AlgorithmProblem 更新 API，成功后关闭 Drawer 并刷新列表

#### Scenario: 切换题型时清空内容
- **WHEN** 管理员在编辑模式下切换题型
- **THEN** 内容区域清空并重新渲染为新题型对应的表单，后端 SHALL 防止产生无效的题型与 Problem 关联组合

## ADDED Requirements

### Requirement: Algorithm problem bank management page
管理端 SHALL 提供独立算法题库页面，展示公共题的分页列表、标题、判题状态、语言、引用次数和更新时间，并支持关键字与状态筛选。

#### Scenario: Open algorithm problem bank
- **WHEN** 有权限的管理员进入算法题库页面
- **THEN** 页面 SHALL 请求并展示公共 AlgorithmProblem 分页数据及每题实际判题状态

#### Scenario: Open private problem from assessment
- **WHEN** 管理员从考核算法题进入其私有 Problem 编辑或详情
- **THEN** 页面 SHALL 展示该私有题但 SHALL NOT 将其加入公共题库列表

#### Scenario: Manage problem usages
- **WHEN** 管理员查看一道题的引用情况
- **THEN** 页面 SHALL 展示引用它的考核时间、题号和分值，并对已引用 READY 题提供派生而非原地编辑入口
