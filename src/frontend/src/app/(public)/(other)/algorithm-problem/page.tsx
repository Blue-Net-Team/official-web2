'use client'

import { useCallback, useEffect, useState } from 'react'
import { useRouter } from 'next/navigation'
import { Empty, Input, Pagination, Select, Spin, Tag } from 'antd'
import {
  ArrowRightOutlined,
  CheckCircleFilled,
  CodeOutlined,
  SearchOutlined,
} from '@ant-design/icons'
import DarkVeil from '@/components/Reactbits/DarkVeil'
import { useAuth } from '@/hooks'
import { algorithmPracticeService } from '@/apis/services/algorithm-practice.service'
import type {
  PracticeProblemListItem,
  PracticeProgressStatus,
} from '@/apis/schema/algorithm-practice.dto'
import type { ProgrammingLanguage } from '@/apis/schema/assessment.dto'

const progressMeta: Record<PracticeProgressStatus, { label: string; className: string }> = {
  NOT_SUBMITTED: { label: '未提交', className: 'text-white/40 border-white/10 bg-white/[0.03]' },
  ATTEMPTED: {
    label: '未通过',
    className: 'text-[#ff8a80] border-[#ff4d4f]/20 bg-[#ff4d4f]/[0.06]',
  },
  ACCEPTED: {
    label: '已通过',
    className: 'text-[#07c160] border-[#07c160]/20 bg-[#07c160]/[0.06]',
  },
}

export default function AlgorithmProblemBankPage() {
  const router = useRouter()
  const { isAuthenticated, checkAuthStatus } = useAuth()
  const [items, setItems] = useState<PracticeProblemListItem[]>([])
  const [total, setTotal] = useState(0)
  const [page, setPage] = useState(0)
  const [keyword, setKeyword] = useState('')
  const [language, setLanguage] = useState<ProgrammingLanguage | undefined>()
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    checkAuthStatus().then((authenticated) => {
      if (!authenticated) router.replace('/login')
    })
  }, [checkAuthStatus, router])

  const fetchProblems = useCallback(async () => {
    setLoading(true)
    try {
      const response = await algorithmPracticeService.listProblems({
        keyword: keyword.trim() || undefined,
        language,
        page,
        size: 10,
      })
      if (response.code === 200 && response.data) {
        setItems(response.data.content ?? [])
        setTotal(response.data.totalElements ?? 0)
      }
    } finally {
      setLoading(false)
    }
  }, [keyword, language, page])

  useEffect(() => {
    if (isAuthenticated) fetchProblems()
  }, [isAuthenticated, fetchProblems])

  return (
    <div className="min-h-screen bg-[#0a0a0c] px-10 py-12 max-sm:px-5 max-sm:py-8 relative overflow-hidden">
      <div className="fixed inset-0 z-0 opacity-70">
        <DarkVeil hueShift={-145} speed={0.45} offsetY={0.15} />
      </div>
      <main className="max-w-6xl mx-auto relative z-1">
        <header className="mb-10 flex flex-col lg:flex-row lg:items-end lg:justify-between gap-6">
          <div>
            <div className="flex items-center gap-2 text-[#8b96ff] text-xs tracking-[0.25em] uppercase mb-3">
              <CodeOutlined /> Algorithm archive
            </div>
            <h1 className="text-4xl max-sm:text-3xl font-bold text-white m-0 mb-3 tracking-tight">
              算法题库
            </h1>
            <p className="text-sm text-white/40 m-0 max-w-xl leading-6">
              每道题都是一次可重复的训练。调试不会留下提交记录，通过之后仍可以继续探索不同解法。
            </p>
          </div>
          <div className="flex gap-3">
            <Input
              prefix={<SearchOutlined className="text-white/30" />}
              placeholder="搜索题目标题"
              value={keyword}
              onChange={(event) => {
                setKeyword(event.target.value)
                setPage(0)
              }}
              onPressEnter={fetchProblems}
              className="w-56"
              allowClear
            />
            <Select
              className="w-36"
              placeholder="全部语言"
              value={language}
              onChange={(value) => {
                setLanguage(value)
                setPage(0)
              }}
              allowClear
              options={['python', 'c', 'cpp', 'java', 'javascript'].map((value) => ({
                value,
                label: value.toUpperCase(),
              }))}
            />
          </div>
        </header>

        {loading ? (
          <div className="min-h-72 flex items-center justify-center">
            <Spin size="large" />
          </div>
        ) : items.length === 0 ? (
          <Empty
            className="py-24"
            description={<span className="text-white/35">当前筛选条件下暂无 READY 公共题</span>}
          />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {items.map((item, index) => {
              const progress = progressMeta[item.progress]
              return (
                <article
                  key={item.id}
                  onClick={() => router.push(`/algorithm-problem/${item.id}`)}
                  className="group cursor-pointer rounded-2xl border border-white/[0.09] bg-white/[0.035] backdrop-blur-xl p-6 transition-all duration-300 hover:-translate-y-1 hover:border-[#6677ff]/40 hover:bg-[#6677ff]/[0.055]"
                  style={{ animationDelay: `${index * 40}ms` }}
                >
                  <div className="flex items-start justify-between gap-4 mb-6">
                    <span className="font-mono text-xs text-white/25">
                      PROBLEM / {String(item.id).padStart(3, '0')}
                    </span>
                    <span
                      className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md border text-xs ${progress.className}`}
                    >
                      {item.progress === 'ACCEPTED' && <CheckCircleFilled />}
                      {progress.label}
                    </span>
                  </div>
                  <h2 className="text-xl font-semibold text-white/90 m-0 mb-4 group-hover:text-white">
                    {item.title}
                  </h2>
                  <div className="flex items-center justify-between gap-4">
                    <div className="flex flex-wrap gap-1.5">
                      {item.languages.map((value) => (
                        <Tag key={value} className="m-0 font-mono text-[10px]">
                          {value}
                        </Tag>
                      ))}
                    </div>
                    <span className="text-[#8b96ff] opacity-0 group-hover:opacity-100 transition-opacity">
                      <ArrowRightOutlined />
                    </span>
                  </div>
                  {item.latestResultCode && (
                    <p className="m-0 mt-4 text-[11px] text-white/30">
                      最近提交：{item.latestResultCode}
                    </p>
                  )}
                </article>
              )
            })}
          </div>
        )}
        {total > 10 && (
          <div className="mt-10 flex justify-center">
            <Pagination
              current={page + 1}
              pageSize={10}
              total={total}
              showSizeChanger={false}
              onChange={(value) => setPage(value - 1)}
            />
          </div>
        )}
      </main>
    </div>
  )
}
