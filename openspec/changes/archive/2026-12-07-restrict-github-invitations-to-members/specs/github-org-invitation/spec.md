## ADDED Requirements

### Requirement: 手动邀请仅限成员及以上角色
GitHub 组织邀请管理页和手动邀请 API SHALL 仅允许角色层级不低于 `MEMBER` 的用户。符合资格的角色包括 `MEMBER`、`DIRECTION_ADMIN` 和 `SUPER_ADMIN`；`CANDIDATE`、无角色或无法识别角色的用户 MUST NOT 被展示为可邀请对象或通过手动邀请 API 邀请。

#### Scenario: 管理员查看邀请管理页
- **WHEN** 管理员打开 GitHub 组织邀请管理页
- **THEN** 用户列表 SHALL 在服务端分页前过滤为成员及以上角色
- **AND** 列表总数与分页结果 SHALL 只统计符合资格的用户
- **AND** 方向和关键词筛选 SHALL 仅作用于符合资格的用户

#### Scenario: 管理员邀请成员及以上用户
- **WHEN** 管理员通过单个或批量邀请 API 邀请成员、方向管理员或超级管理员
- **THEN** 系统 SHALL 按现有流程尝试发送 GitHub 组织邀请并返回结果

#### Scenario: 管理员直接邀请考生
- **WHEN** 管理员通过单个或批量邀请 API 提交考生用户 ID
- **THEN** 系统 SHALL 返回该用户邀请失败及明确原因
- **AND** 系统 MUST NOT 调用 GitHub 邀请服务

#### Scenario: 批量邀请包含不符合资格用户
- **WHEN** 批量邀请同时包含成员及以上用户和考生
- **THEN** 系统 SHALL 继续处理所有用户
- **AND** 只有符合资格的用户 SHALL 进入 GitHub 邀请流程
- **AND** 汇总及明细 SHALL 将不符合资格的用户计为失败
