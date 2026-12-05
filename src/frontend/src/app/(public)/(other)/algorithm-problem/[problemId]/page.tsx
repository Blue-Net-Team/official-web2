'use client'

import { useCallback, useEffect, useMemo, useState } from 'react'
import { useParams, useRouter } from 'next/navigation'
import {
  ArrowLeftOutlined,
  CheckCircleFilled,
  ClearOutlined,
  ExperimentOutlined,
  HistoryOutlined,
  PlayCircleOutlined,
  SendOutlined,
} from '@ant-design/icons'
import { Button, Drawer, Empty, Pagination, Select, Spin, Tag, message } from 'antd'
import DarkVeil from '@/components/Reactbits/DarkVeil'
import SmokedGlassCard from '@/components/SmokedGlassCard'
import CodeEditor from '@/components/CodeEditor'
import { AlgorithmStatement, StemCard } from '@/components/Assessment/QuestionStatement'
import JudgeResultPanel from '@/components/Judge/JudgeResultPanel'
import { LANGUAGE_LABELS } from '@/components/Assessment/QuestionDetail/constants'
import { useAuth } from '@/hooks'
import { algorithmPracticeService } from '@/apis/services/algorithm-practice.service'
import type {
  PracticeJobPollingResponse,
  PracticeProblemDetail,
  PracticeSubmissionDetail,
  PracticeSubmissionSummary,
} from '@/apis/schema/algorithm-practice.dto'
import type { AlgorithmTestcaseType, ProgrammingLanguage } from '@/apis/schema/assessment.dto'
import {
  clearPracticeDraft,
  loadPracticeDraft,
  savePracticeDraft,
} from '@/components/AlgorithmPractice/practiceDraft'

type RunMode = Exclude<AlgorithmTestcaseType, 'FORMAL'>

export default function AlgorithmPracticeDetailPage() {
  const params = useParams()
  const router = useRouter()
  const problemId = Number(params.problemId)
  const { isAuthenticated, checkAuthStatus, userInfo } = useAuth()
  const [problem, setProblem] = useState<PracticeProblemDetail | null>(null)
  const [history, setHistory] = useState<PracticeSubmissionSummary[]>([])
  const [historyTotal, setHistoryTotal] = useState(0)
  const [historyPage, setHistoryPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [unavailable, setUnavailable] = useState(false)
  const [language, setLanguage] = useState<ProgrammingLanguage | null>(null)
  const [codes, setCodes] = useState<Partial<Record<ProgrammingLanguage, string>>>({})
  const [runMode, setRunMode] = useState<RunMode>('DEFAULT_RUN')
  const [customInput, setCustomInput] = useState('')
  const [judgeResult, setJudgeResult] = useState<PracticeJobPollingResponse | null>(null)
  const [pollingJobId, setPollingJobId] = useState<number | null>(null)
  const [working, setWorking] = useState(false)
  const [selectedSubmission, setSelectedSubmission] = useState<PracticeSubmissionDetail | null>(
    null
  )

  useEffect(() => {
    checkAuthStatus().then((authenticated) => {
      if (!authenticated) router.replace('/login')
    })
  }, [checkAuthStatus, router])

  const fetchHistory = useCallback(
    async (page = 0) => {
      const response = await algorithmPracticeService.listSubmissions(problemId, page, 10)
      if (response.code === 200 && response.data) {
        setHistory(response.data.content ?? [])
        setHistoryTotal(response.data.totalElements ?? 0)
      }
    },
    [problemId]
  )

  useEffect(() => {
    if (!isAuthenticated) return
    setLoading(true)
    algorithmPracticeService
      .getProblem(problemId)
      .then((response) => {
        if (response.code === 200 && response.data) setProblem(response.data)
      })
      .catch(() => setUnavailable(true))
      .finally(() => setLoading(false))
    fetchHistory().catch(() => setUnavailable(true))
  }, [isAuthenticated, problemId, fetchHistory])

  const languages = useMemo(
    () => Object.keys(problem?.content.starterCode ?? {}) as ProgrammingLanguage[],
    [problem]
  )

  useEffect(() => {
    if (!language && languages.length > 0) setLanguage(languages[0])
  }, [language, languages])

  useEffect(() => {
    if (!language || !userInfo || !problem) return
    const draft = loadPracticeDraft(userInfo.id, problemId, language)
    if (draft !== null) {
      setCodes((current) => ({ ...current, [language]: draft }))
      return
    }
    const latest = history.find((item) => item.language === language)
    if (latest) {
      algorithmPracticeService
        .getSubmission(latest.id)
        .then((response) => {
          if (response.code === 200 && response.data) {
            setCodes((current) => ({ ...current, [language]: response.data!.sourceCode }))
          }
        })
        .catch(() => undefined)
    } else {
      setCodes((current) => ({
        ...current,
        [language]: problem.content.starterCode?.[language] ?? '',
      }))
    }
  }, [language, userInfo, problem, problemId, history])

  const code = language ? (codes[language] ?? '') : ''
  const accepted = history.some((item) => item.resultCode === 'AC')
  const currentLimit = problem?.languageLimits.find((item) => item.language === language)

  const updateCode = (value: string) => {
    if (!language || !userInfo) return
    setCodes((current) => ({ ...current, [language]: value }))
    savePracticeDraft(userInfo.id, problemId, language, value)
  }

  const startJob = (response: Awaited<ReturnType<typeof algorithmPracticeService.run>>) => {
    if (response.code === 200 && response.data) {
      const data = response.data
      setJudgeResult({
        judgeJobId: data.judgeJobId,
        testcaseType: data.testcaseType,
        status: 'PENDING',
        statusMessage: '等待判题',
        caseResults: [],
        submission: null,
      })
      setPollingJobId(data.judgeJobId)
    }
  }

  const handleRun = async () => {
    if (!language || !code.trim()) return message.warning('请选择语言并输入代码')
    setWorking(true)
    try {
      startJob(
        await algorithmPracticeService.run(problemId, {
          language,
          sourceCode: code,
          testcaseType: runMode,
          customInput: runMode === 'CUSTOM_RUN' ? customInput : null,
        })
      )
    } finally {
      setWorking(false)
    }
  }

  const handleSubmit = async () => {
    if (!language || !code.trim()) return message.warning('请选择语言并输入代码')
    if (!currentLimit) return message.warning('该语言尚未确认正式判题资源限制')
    setWorking(true)
    try {
      startJob(await algorithmPracticeService.submit(problemId, { language, sourceCode: code }))
      message.success('正式提交已创建，正在判题')
    } finally {
      setWorking(false)
    }
  }

  useEffect(() => {
    if (!pollingJobId) return
    let stopped = false
    const poll = async () => {
      try {
        const response = await algorithmPracticeService.getJob(pollingJobId)
        if (stopped || response.code !== 200 || !response.data) return
        const result = response.data
        setJudgeResult(result)
        if (result.status === 'SUCCEEDED' || result.status === 'FAILED_REVIEW_REQUIRED') {
          setPollingJobId(null)
          if (result.testcaseType === 'FORMAL') fetchHistory(historyPage)
        }
      } catch {
        // 临时网络错误保留轮询；题目下架时停止并展示不可用状态。
      }
    }
    poll()
    const timer = window.setInterval(poll, 1500)
    return () => {
      stopped = true
      window.clearInterval(timer)
    }
  }, [pollingJobId, fetchHistory, historyPage])

  const openSubmission = async (id: number) => {
    const response = await algorithmPracticeService.getSubmission(id)
    if (response.code === 200 && response.data) setSelectedSubmission(response.data)
  }

  const clearDraft = () => {
    if (!language || !userInfo || !problem) return
    clearPracticeDraft(userInfo.id, problemId, language)
    updateCode(problem.content.starterCode?.[language] ?? '')
    message.success('已恢复初始代码')
  }

  return (
    <div className="min-h-screen bg-[#0a0a0c] p-8 max-sm:p-4 relative overflow-x-hidden">
      <div className="fixed inset-0 z-0 opacity-60">
        <DarkVeil hueShift={-145} speed={0.4} />
      </div>
      <main className="max-w-[1440px] mx-auto relative z-1">
        <div className="flex items-center justify-between mb-6">
          <Button
            type="text"
            icon={<ArrowLeftOutlined />}
            onClick={() => router.push('/algorithm-problem')}
          >
            返回题库
          </Button>
          {accepted && (
            <Tag color="success" icon={<CheckCircleFilled />}>
              已曾经通过
            </Tag>
          )}
        </div>
        {loading ? (
          <div className="min-h-[50vh] flex justify-center items-center">
            <Spin size="large" />
          </div>
        ) : unavailable || !problem ? (
          <Empty
            className="py-32"
            description={<span className="text-white/40">题目不存在或当前不可练习</span>}
          />
        ) : (
          <div className="grid grid-cols-1 xl:grid-cols-[minmax(0,1fr)_380px] gap-6 items-start">
            <div className="flex flex-col gap-5 min-w-0">
              <StemCard title={problem.title} content={problem.content.content} />
              <SmokedGlassCard radius={12} className="flex flex-col gap-5">
                <AlgorithmStatement
                  inputDescription={problem.content.inputDescription}
                  outputDescription={problem.content.outputDescription}
                  constraints={problem.content.constraints}
                  examples={problem.content.examples}
                />
              </SmokedGlassCard>
              <SmokedGlassCard radius={12} className="flex flex-col gap-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-2">
                    <ExperimentOutlined className="text-[#8b96ff]" />
                    <h2 className="text-base font-semibold text-white m-0">练习工作台</h2>
                  </div>
                  <div className="flex items-center gap-2">
                    <Select
                      className="min-w-32"
                      value={language ?? undefined}
                      onChange={setLanguage}
                      options={languages.map((value) => ({ value, label: LANGUAGE_LABELS[value] }))}
                    />
                    <Button icon={<ClearOutlined />} onClick={clearDraft} title="清除本地草稿" />
                  </div>
                </div>
                {currentLimit && (
                  <div className="text-xs text-white/35">
                    正式限制：{currentLimit.timeLimitMs} ms · {currentLimit.memoryLimitKb} KB · 输出{' '}
                    {currentLimit.outputLimitKb} KB
                  </div>
                )}
                <CodeEditor
                  value={code}
                  onChange={updateCode}
                  language={language}
                  height={420}
                  placeholder="编写标准输入输出代码"
                />
                <div className="flex flex-wrap gap-2">
                  <Button
                    type={runMode === 'DEFAULT_RUN' ? 'primary' : 'default'}
                    onClick={() => setRunMode('DEFAULT_RUN')}
                  >
                    默认用例
                  </Button>
                  <Button
                    type={runMode === 'CUSTOM_RUN' ? 'primary' : 'default'}
                    onClick={() => setRunMode('CUSTOM_RUN')}
                  >
                    自定义输入
                  </Button>
                </div>
                {runMode === 'CUSTOM_RUN' && (
                  <textarea
                    value={customInput}
                    onChange={(event) => setCustomInput(event.target.value)}
                    spellCheck={false}
                    className="min-h-28 rounded-lg bg-black/30 border border-white/10 p-3 text-xs font-mono text-white/70 outline-none focus:border-[#6677ff]"
                    placeholder="输入自定义 stdin；自定义运行不判断 AC/WA，也不进入提交历史"
                  />
                )}
                <div className="flex flex-wrap justify-end gap-3">
                  <Button
                    icon={<PlayCircleOutlined />}
                    loading={working}
                    disabled={!!pollingJobId}
                    onClick={handleRun}
                  >
                    运行调试
                  </Button>
                  <Button
                    type="primary"
                    icon={<SendOutlined />}
                    loading={working}
                    disabled={!!pollingJobId || !currentLimit}
                    onClick={handleSubmit}
                  >
                    正式提交
                  </Button>
                </div>
              </SmokedGlassCard>
              <JudgeResultPanel
                judgeResult={judgeResult}
                resultCode={judgeResult?.submission?.resultCode}
              />
            </div>
            <SmokedGlassCard radius={12} className="flex flex-col gap-4 xl:sticky xl:top-6">
              <div className="flex items-center gap-2">
                <HistoryOutlined className="text-[#8b96ff]" />
                <h2 className="text-base font-semibold text-white m-0">提交历史</h2>
              </div>
              <p className="text-xs text-white/30 m-0">只记录正式提交，调试运行不会出现在这里。</p>
              {history.length === 0 ? (
                <Empty
                  image={Empty.PRESENTED_IMAGE_SIMPLE}
                  description={<span className="text-white/30">暂无提交</span>}
                />
              ) : (
                <div className="flex flex-col gap-2">
                  {history.map((item) => (
                    <button
                      key={item.id}
                      onClick={() => openSubmission(item.id)}
                      className="text-left rounded-xl border border-white/[0.08] bg-white/[0.025] p-3 hover:border-[#6677ff]/35"
                    >
                      <div className="flex justify-between gap-2">
                        <span className="text-sm text-white/70">
                          {LANGUAGE_LABELS[item.language]}
                        </span>
                        <Tag className="m-0">{item.resultCode ?? item.status}</Tag>
                      </div>
                      <div className="mt-2 text-[11px] text-white/30">
                        #{item.id} · {item.acceptedCount}/{item.testcaseCount} 用例
                      </div>
                    </button>
                  ))}
                </div>
              )}
              {historyTotal > 10 && (
                <Pagination
                  simple
                  current={historyPage + 1}
                  pageSize={10}
                  total={historyTotal}
                  onChange={(page) => {
                    setHistoryPage(page - 1)
                    fetchHistory(page - 1)
                  }}
                />
              )}
            </SmokedGlassCard>
          </div>
        )}
      </main>
      <Drawer
        title={`提交 #${selectedSubmission?.submission.id ?? ''}`}
        width={720}
        open={!!selectedSubmission}
        onClose={() => setSelectedSubmission(null)}
      >
        {selectedSubmission && (
          <div className="flex flex-col gap-5">
            <div className="flex gap-2">
              <Tag>{selectedSubmission.submission.language}</Tag>
              <Tag>
                {selectedSubmission.submission.resultCode ?? selectedSubmission.submission.status}
              </Tag>
            </div>
            <pre className="whitespace-pre-wrap break-words rounded-lg bg-black/30 p-4 text-xs text-white/70 max-h-96 overflow-auto">
              {selectedSubmission.sourceCode}
            </pre>
            <JudgeResultPanel
              judgeResult={{
                status: selectedSubmission.submission.status,
                statusMessage: selectedSubmission.submission.statusMessage,
                testcaseType: 'FORMAL',
                caseResults: selectedSubmission.caseResults,
              }}
              resultCode={selectedSubmission.submission.resultCode}
            />
          </div>
        )}
      </Drawer>
    </div>
  )
}
