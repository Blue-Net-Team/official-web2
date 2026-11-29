## Purpose

管理端考题管理界面：按方向与考核时间筛选考题，完成题目与选项答案的增删改查、Markdown 题干与算法题题面字段（输入说明 / 输出说明 / 数据范围）的编辑与预览、只读详情渲染、附件管理以及权限控制。

## Requirements

### Requirement: Steps 引导筛选考题范围
管理页面 SHALL 使用 AntD Steps 组件引导管理员依次选择方向和考核时间，选定后展示考题管理表格。

#### Scenario: 初始进入页面
- **WHEN** 管理员访问 `/admin/assessment/question`
- **THEN** 显示 Steps 组件，当前步骤为 Step 1（选择方向），展示方向选择列表

#### Scenario: 选择方向后进入 Step 2
- **WHEN** 管理员在 Step 1 选择一个方向
- **THEN** Steps 前进到 Step 2（选择考核时间），加载该方向下的考核时间列表

#### Scenario: 选择考核时间后进入 Step 3
- **WHEN** 管理员在 Step 2 选择一个考核时间
- **THEN** Steps 前进到 Step 3（管理考题），加载该考核时间下的考题表格

#### Scenario: Steps 返回上一步
- **WHEN** 管理员点击 Steps 的上一步或点击已完成的 Step
- **THEN** 返回对应步骤，保留之前的选择状态

#### Scenario: DIRECTION_ADMIN 权限限制
- **WHEN** DIRECTION_ADMIN 访问页面
- **THEN** Step 1 自动选中其方向并跳到 Step 2，不允许选择其他方向

### Requirement: 考题列表展示
Step 3 SHALL 展示考题表格，包含题号、题型、标题、分值、附件、操作列。

#### Scenario: 考题表格展示
- **WHEN** 进入 Step 3
- **THEN** 表格展示当前考核时间下的所有考题，按题号排序，列包含：题号、题型（Tag）、标题、分值、附件标识、操作按钮

#### Scenario: 无考题时的空状态
- **WHEN** 当前考核时间下无考题
- **THEN** 表格显示空状态提示"暂无考题，点击新增添加"

#### Scenario: DIRECTION_ADMIN 操作限制
- **WHEN** DIRECTION_ADMIN 查看非自己方向的考核时间下的考题
- **THEN** 仅显示查看权限，不显示新增/编辑/删除按钮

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

### Requirement: 删除考题
管理员 SHALL 能删除考题，删除前需确认。

#### Scenario: 删除确认弹窗
- **WHEN** 管理员点击考题的删除按钮
- **THEN** 弹出确认 Modal，显示"确认删除考题「{标题}」？此操作不可撤销"

#### Scenario: 确认删除
- **WHEN** 管理员在确认弹窗中点击"确认删除"
- **THEN** 系统调用 `DELETE /admin/assessment-questions/{id}`，成功后刷新列表

#### Scenario: 删除失败
- **WHEN** 后端返回删除失败
- **THEN** 显示错误提示信息

### Requirement: 查看考题详情
管理员 SHALL 能通过 Drawer 查看考题详情（只读模式）。

#### Scenario: 点击行查看详情
- **WHEN** 管理员点击表格中的一行
- **THEN** 打开 Drawer 只读模式，展示考题所有信息，底部有"编辑"和"删除"按钮

### Requirement: 考题附件管理
管理员 SHALL 能为考题上传/更换附件。

#### Scenario: 上传附件
- **WHEN** 管理员在表单中上传文件
- **THEN** 文件通过 `POST /file/upload?type=ASSESSMENT_ATTACHMENT` 上传，返回的 fileId 作为 attachmentId

#### Scenario: 更换附件
- **WHEN** 管理员在编辑模式下重新上传文件
- **THEN** 新的 fileId 替换原有的 attachmentId

### Requirement: 权限控制
管理页面 SHALL 根据用户角色限制操作权限。

#### Scenario: SUPER_ADMIN 全部权限
- **WHEN** SUPER_ADMIN 访问考题管理页面
- **THEN** 可以选择所有方向、管理所有考核时间的考题

#### Scenario: DIRECTION_ADMIN 方向限制
- **WHEN** DIRECTION_ADMIN 访问考题管理页面
- **THEN** Step 1 自动选中其方向，只能管理该方向考核时间下的考题

### Requirement: Markdown question stem editing
The admin question drawer SHALL allow administrators to write Markdown content for every question type that has a stem content field, and additionally for the algorithm question statement fields `inputDescription`, `outputDescription`, `constraints`, and each example's `explanation`, with all statement editing controls placed in the left pane of the statement editing area.

#### Scenario: Edit file upload question stem as Markdown
- **WHEN** an administrator creates or edits a file upload question
- **THEN** the stem field accepts Markdown content and saves it to the existing `content.content` string field

#### Scenario: Edit choice question stem as Markdown
- **WHEN** an administrator creates or edits a single choice or multiple choice question
- **THEN** the stem field accepts Markdown content and saves it to the existing `content.content` string field without changing option or answer fields

#### Scenario: Edit algorithm question stem as Markdown
- **WHEN** an administrator creates or edits an algorithm question
- **THEN** the stem field accepts Markdown content and saves it to the existing `content.content` string field without changing test case, time limit, or memory limit fields

#### Scenario: Edit algorithm statement fields as Markdown
- **WHEN** an administrator creates or edits an algorithm question
- **THEN** the input description, output description, and constraints fields accept Markdown content including LaTeX math, and save the raw Markdown source to the existing `content.inputDescription`, `content.outputDescription`, and `content.constraints` string fields without changing the request contract

#### Scenario: Edit example explanation as Markdown
- **WHEN** an administrator writes the explanation of a statement example
- **THEN** the field accepts Markdown content including LaTeX math and saves the raw source to the existing `content.examples[].explanation` string field without changing the request contract

#### Scenario: Example input and expected output stay plain text
- **WHEN** an administrator writes the input or expected output of a statement example
- **THEN** those values remain plain text and are rendered as verbatim code, without Markdown or math interpretation

#### Scenario: Statement editing controls share one column
- **WHEN** an administrator edits an algorithm question on a viewport at or above the medium breakpoint
- **THEN** the stem, input description, output description, constraints, examples, default run testcases, and language template controls all appear in the left pane and no field renders its own nested edit-preview split

### Requirement: Markdown question stem preview
The admin question drawer SHALL provide a candidate-facing statement preview in the right pane of the statement editing area while creating or editing a question, replacing the per-field preview of the question stem.

#### Scenario: Desktop preview layout
- **WHEN** an administrator edits a question on a desktop-size viewport
- **THEN** the drawer uses a wide responsive layout and displays the statement editing controls and the rendered statement preview side by side

#### Scenario: Drawer and panes scroll independently
- **WHEN** an administrator edits a question on a viewport too short to show the whole statement area
- **THEN** the drawer body scrolls vertically as the single scroll container while the preview pane keeps its own vertical scrollbar bounded by the viewport height, and the edit pane grows with its content instead of being squeezed into a short strip

#### Scenario: Markdown editors grow with their content
- **WHEN** an administrator writes a longer stem, statement description, or example explanation
- **THEN** that Markdown editor grows in height up to a per-field cap instead of staying fixed at a few visible lines

#### Scenario: Mobile preview layout
- **WHEN** an administrator edits a question on a mobile-size viewport
- **THEN** the drawer uses a full-screen layout and provides a single-column edit and preview switch

#### Scenario: Preview updates from current form value
- **WHEN** an administrator changes any statement text
- **THEN** the preview reflects the current unsaved form value without requiring the question to be saved

#### Scenario: Empty preview state
- **WHEN** every statement field is empty
- **THEN** the preview displays a clear empty state instead of rendering a blank or broken area

#### Scenario: Partial content preview
- **WHEN** only some statement fields have content
- **THEN** the preview renders only the sections that have content and omits the empty ones

#### Scenario: Preview shows candidate layout not field order
- **WHEN** the preview renders an algorithm question statement
- **THEN** it presents the sections in the candidate-facing three-column compact layout rather than as stacked full-width preview boxes

### Requirement: Markdown question stem read-only rendering
The admin question drawer SHALL render the candidate-facing statement preview as Markdown when displaying question details in read-only mode, without any editing controls.

#### Scenario: View existing Markdown stem
- **WHEN** an administrator opens a question in view mode
- **THEN** the drawer renders the statement preview as sanitized Markdown

#### Scenario: View existing plain text stem
- **WHEN** an administrator opens a question whose stem was previously stored as plain text
- **THEN** the drawer renders the stem legibly as Markdown-compatible text

#### Scenario: View algorithm statement fields in read-only mode
- **WHEN** an administrator opens an algorithm question in view mode
- **THEN** the drawer renders the statement preview with LaTeX math and does not display any statement editing controls or disabled input boxes

#### Scenario: Read-only formula overflow in the narrow view drawer
- **WHEN** a statement field contains a display formula wider than the view-mode drawer
- **THEN** the rendered formula stays inside its container and the horizontal overflow is scrollable instead of breaking the drawer layout

### Requirement: Safe Markdown rendering
The admin question drawer SHALL sanitize rendered Markdown and MUST NOT execute raw HTML or scripts from question stem or statement field content.

#### Scenario: Raw HTML in stem content
- **WHEN** a question stem contains raw HTML or script-like content
- **THEN** the admin preview and read-only display do not execute that HTML or script

#### Scenario: Raw HTML in statement fields
- **WHEN** a statement field contains raw HTML or script-like content
- **THEN** the admin preview and read-only display do not execute that HTML or script while still rendering any LaTeX math in the same content

#### Scenario: Malformed formula in statement field
- **WHEN** a statement field contains invalid LaTeX
- **THEN** the admin preview shows the invalid expression highlighted as an error and the remaining content still renders

### Requirement: Single scroll container in the question drawer
The admin question drawer SHALL use its body as the only vertical scroll container for all statement editing tabs, and MUST NOT nest a second vertical scroll container inside a tab panel.

#### Scenario: Judge configuration tab scrolls with the drawer
- **WHEN** an administrator opens the judge configuration tab on a viewport too short for its content
- **THEN** the judge configuration fields scroll as part of the drawer body and no inner panel renders its own vertical scrollbar

#### Scenario: Language limit tab scrolls with the drawer
- **WHEN** an administrator opens the language limit tab on a viewport too short for its content
- **THEN** the language limit content scrolls as part of the drawer body and no inner panel renders its own vertical scrollbar

#### Scenario: Embedded editors are not clipped by a nested scroller
- **WHEN** a tab panel contains code editors or select dropdowns
- **THEN** those controls render at their configured heights and their popups are not clipped by an inner scroll container

#### Scenario: Tab navigation scrolls away with the content
- **WHEN** the drawer body is scrolled down inside any statement tab
- **THEN** the tab navigation bar scrolls up together with the metadata and MUST NOT stay pinned over the content above it

#### Scenario: Switching tabs resets the scroll position
- **WHEN** an administrator switches from one statement tab to another while the drawer body is scrolled
- **THEN** the drawer body scroll position returns to the top of the newly selected tab

#### Scenario: Drawer keeps a fixed header and footer
- **WHEN** the drawer body scrolls
- **THEN** the drawer title and the footer action buttons remain fixed and do not scroll out of view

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
