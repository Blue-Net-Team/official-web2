'use client'

import { useEffect, useState } from 'react'
import { Form, Radio, Select } from 'antd'
import { adminAlgorithmProblemService } from '@/apis/services/admin-algorithm-problem.service'
import type { AlgorithmProblemDTO } from '@/apis/schema/algorithm-problem.dto'

interface Props {
  onSelect: (problem: AlgorithmProblemDTO) => void
}

export default function AlgorithmSourceFields({ onSelect }: Props) {
  const mode = Form.useWatch('algorithmSourceMode')
  const [problems, setProblems] = useState<AlgorithmProblemDTO[]>([])
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    setLoading(true)
    adminAlgorithmProblemService
      .list({ judgeStatus: 'READY', page: 0, size: 100 })
      .then((res) => setProblems(res.data?.content ?? []))
      .finally(() => setLoading(false))
  }, [])

  return (
    <>
      <Form.Item name="algorithmSourceMode" label="算法题来源" rules={[{ required: true }]}>
        <Radio.Group
          options={[
            { value: 'REFERENCE', label: '从题库直接引用' },
            { value: 'NEW', label: '完全新建' },
            { value: 'FORK', label: '基于已有题修改' },
          ]}
          optionType="button"
          buttonStyle="solid"
        />
      </Form.Item>
      {mode !== 'NEW' && (
        <Form.Item
          name="sourceProblemId"
          label={mode === 'REFERENCE' ? 'READY 公共题' : '来源题'}
          rules={[{ required: true, message: '请选择算法题' }]}
        >
          <Select
            showSearch
            loading={loading}
            placeholder="搜索并选择 READY 算法题"
            optionFilterProp="label"
            onChange={(id) => {
              const problem = problems.find((item) => item.id === id)
              if (problem) onSelect(problem)
            }}
            options={problems.map((problem) => ({
              value: problem.id,
              label: `${problem.title}（引用 ${problem.referenceCount} 次）`,
            }))}
          />
        </Form.Item>
      )}
      {mode === 'REFERENCE' && (
        <div className="mb-4 text-xs text-white/45">
          公共 READY 题同时开放给所有登录用户练习，包括考核进行中；答案和成绩仍按各考核独立计算。
        </div>
      )}
      {mode !== 'REFERENCE' && (
        <Form.Item
          name="problemScope"
          label="收录范围"
          rules={[{ required: true }]}
          extra="收录 BANK 后，READY 状态将对所有登录用户开放练习"
        >
          <Radio.Group
            options={[
              { value: 'PRIVATE', label: '仅当前考核私有' },
              { value: 'BANK', label: '同时收录公共题库' },
            ]}
            optionType="button"
            buttonStyle="solid"
          />
        </Form.Item>
      )}
    </>
  )
}
