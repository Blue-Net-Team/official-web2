'use client'

import { useCallback, useEffect, useState } from 'react'
import { App, Button, Input, Modal, Popconfirm, Select, Space, Table, Tag } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import type { ColumnsType } from 'antd/es/table'
import { adminAlgorithmProblemService } from '@/apis/services/admin-algorithm-problem.service'
import type {
  AlgorithmProblemDTO,
  AlgorithmProblemUsageDTO,
} from '@/apis/schema/algorithm-problem.dto'
import type { AssessmentQuestionDTO, JudgeProblemConfigStatus } from '@/apis/schema/assessment.dto'
import QuestionDrawer, { type DrawerMode } from '../assessment/question/QuestionDrawer'
import { formatTime } from '../assessment/judge/shared'

const STATUS_OPTIONS: { value: JudgeProblemConfigStatus; label: string }[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'GENERATING', label: '生成中' },
  { value: 'GENERATED', label: '已生成' },
  { value: 'BENCHMARKING', label: '测速中' },
  { value: 'READY', label: 'READY' },
  { value: 'FAILED', label: '失败' },
]

function asQuestion(problem: AlgorithmProblemDTO): AssessmentQuestionDTO {
  return {
    id: problem.id,
    algorithmProblemId: problem.id,
    assessmentTimeId: 0,
    questionNo: 1,
    questionType: 'ALGORITHM',
    title: problem.title,
    content: problem.content,
    attachmentId: null,
    score: 0,
    answered: null,
    referenceCount: problem.referenceCount,
  }
}

export default function AlgorithmProblemBankPage() {
  const { message: messageApi } = App.useApp()
  const [problems, setProblems] = useState<AlgorithmProblemDTO[]>([])
  const [loading, setLoading] = useState(false)
  const [page, setPage] = useState(0)
  const [total, setTotal] = useState(0)
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<JudgeProblemConfigStatus>()
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [drawerMode, setDrawerMode] = useState<DrawerMode>('view')
  const [selected, setSelected] = useState<AlgorithmProblemDTO | null>(null)
  const [usages, setUsages] = useState<AlgorithmProblemUsageDTO[]>([])
  const [usageOpen, setUsageOpen] = useState(false)

  const refresh = useCallback(async () => {
    setLoading(true)
    try {
      const res = await adminAlgorithmProblemService.list({
        keyword: keyword || undefined,
        judgeStatus: status,
        page,
        size: 20,
      })
      setProblems(res.data?.content ?? [])
      setTotal(res.data?.totalElements ?? 0)
    } finally {
      setLoading(false)
    }
  }, [keyword, status, page])

  useEffect(() => {
    void refresh()
  }, [refresh])

  const openDrawer = (problem: AlgorithmProblemDTO | null, mode: DrawerMode) => {
    setSelected(problem)
    setDrawerMode(mode)
    setDrawerOpen(true)
  }

  const showUsages = async (problem: AlgorithmProblemDTO) => {
    const res = await adminAlgorithmProblemService.usages(problem.id)
    setUsages(res.data ?? [])
    setUsageOpen(true)
  }

  const remove = async (problem: AlgorithmProblemDTO) => {
    await adminAlgorithmProblemService.delete(problem.id)
    messageApi.success('删除成功')
    setDrawerOpen(false)
    await refresh()
  }

  const columns: ColumnsType<AlgorithmProblemDTO> = [
    { title: 'ID', dataIndex: 'id', width: 70 },
    { title: '标题', dataIndex: 'title', ellipsis: true },
    {
      title: '判题状态',
      dataIndex: 'judgeStatus',
      width: 130,
      render: (value: string) => (
        <Tag color={value === 'READY' ? 'green' : value === 'FAILED' ? 'red' : 'blue'}>{value}</Tag>
      ),
    },
    { title: '引用次数', dataIndex: 'referenceCount', width: 100 },
    {
      title: '更新时间',
      dataIndex: 'updatedAt',
      width: 170,
      render: (value: string | null) => formatTime(value),
    },
    {
      title: '操作',
      key: 'actions',
      width: 330,
      render: (_, problem) => (
        <Space wrap size={4}>
          <Button size="small" type="link" onClick={() => openDrawer(problem, 'view')}>
            查看
          </Button>
          <Button size="small" type="link" onClick={() => openDrawer(problem, 'edit')}>
            编辑
          </Button>
          <Button
            size="small"
            type="link"
            onClick={async () => {
              await adminAlgorithmProblemService.fork(problem.id)
              messageApi.success('已派生私有草稿题')
              await refresh()
            }}
          >
            派生
          </Button>
          <Button size="small" type="link" onClick={() => showUsages(problem)}>
            引用
          </Button>
          <Button
            size="small"
            type="link"
            onClick={async () => {
              await adminAlgorithmProblemService.changeScope(
                problem.id,
                problem.scope === 'BANK' ? 'PRIVATE' : 'BANK'
              )
              messageApi.success(
                problem.scope === 'BANK'
                  ? '已取消公共收录，练习历史不再对考生开放'
                  : '已收录公共题库，READY 后将对所有登录用户开放练习'
              )
              await refresh()
            }}
          >
            {problem.scope === 'BANK' ? '取消收录' : '收录'}
          </Button>
          <Popconfirm
            title="确认永久删除该算法题？"
            description="将同时删除全部练习提交、判题任务和用例结果；存在活动练习任务时需稍后重试。"
            okText="永久删除"
            cancelText="取消"
            onConfirm={() => remove(problem)}
          >
            <Button size="small" type="link" danger disabled={problem.referenceCount > 0}>
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ]

  return (
    <div className="p-6">
      <div className="mb-5 flex items-center justify-between gap-4">
        <h2 className="m-0 text-xl font-medium text-white/90">算法题库</h2>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => openDrawer(null, 'create')}>
          新建算法题
        </Button>
      </div>
      <Space className="mb-4" wrap>
        <Input.Search
          allowClear
          placeholder="按标题搜索"
          className="w-72"
          onSearch={(value) => {
            setPage(0)
            setKeyword(value)
          }}
        />
        <Select
          allowClear
          placeholder="判题状态"
          className="w-44"
          options={STATUS_OPTIONS}
          value={status}
          onChange={(value) => {
            setPage(0)
            setStatus(value)
          }}
        />
      </Space>
      <Table
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={problems}
        scroll={{ x: 1100 }}
        pagination={{
          current: page + 1,
          pageSize: 20,
          total,
          onChange: (next) => setPage(next - 1),
        }}
      />
      <QuestionDrawer
        open={drawerOpen}
        question={selected ? asQuestion(selected) : null}
        assessmentTimeId={null}
        mode={drawerMode}
        problemMode
        onClose={() => setDrawerOpen(false)}
        onSuccess={() => {
          setDrawerOpen(false)
          void refresh()
        }}
        onDelete={() => selected && void remove(selected)}
        onEdit={() => setDrawerMode('edit')}
      />
      <Modal
        title="考核引用情况"
        open={usageOpen}
        footer={null}
        onCancel={() => setUsageOpen(false)}
      >
        <Table
          rowKey="questionId"
          size="small"
          dataSource={usages}
          pagination={false}
          columns={[
            { title: '考题 ID', dataIndex: 'questionId' },
            { title: '考核时间 ID', dataIndex: 'assessmentTimeId' },
            { title: '题号', dataIndex: 'questionNo' },
            { title: '分值', dataIndex: 'score' },
          ]}
        />
      </Modal>
    </div>
  )
}
