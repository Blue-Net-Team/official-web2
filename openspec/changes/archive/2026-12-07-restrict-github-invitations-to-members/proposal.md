## Why

GitHub 组织邀请管理页当前复用未限制角色的用户列表，导致考生也出现在可邀请列表中；同时手动邀请接口缺少受邀者角色校验，无法保证“仅成员及以上可邀请”的业务规则。

## What Changes

- 邀请管理页查询用户时仅返回 `MEMBER`、`DIRECTION_ADMIN`、`SUPER_ADMIN`，并保持搜索、方向和分页统计正确。
- 管理员用户列表查询增加可选的最低角色过滤能力，不影响现有未传该参数的调用。
- 单个及批量手动邀请在后端校验受邀者角色；考生邀请失败且不调用 GitHub API。
- 保持考核通过并晋升为成员后的自动邀请行为不变。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `github-org-invitation`: 明确邀请管理页和手动邀请接口仅允许成员及以上角色的用户。

## Impact

- 后端：管理员用户列表查询 DTO/Query、应用服务、用户仓储查询，以及 GitHub 邀请管理应用服务。
- 前端：`/admin/github-invitations` 查询参数与类型定义。
- 测试：应用服务、仓储过滤和邀请页相关验证。
- API：管理员用户列表新增可选 `minimumRole` 查询参数，现有请求保持兼容。
