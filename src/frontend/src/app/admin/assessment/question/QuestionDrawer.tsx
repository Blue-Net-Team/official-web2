'use client'

import {
  useCallback,
  useDeferredValue,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import {
  Alert,
  App,
  Button,
  Checkbox,
  Drawer,
  Form,
  Grid,
  Input,
  InputNumber,
  Modal,
  Popconfirm,
  Radio,
  Segmented,
  Select,
  Space,
  Tabs,
  Tag,
  Upload,
} from 'antd'
import {
  MinusCircleOutlined,
  PaperClipOutlined,
  PlusOutlined,
  ReloadOutlined,
  SignatureOutlined,
} from '@ant-design/icons'
import type {
  AlgorithmTestCase,
  AssessmentQuestionDTO,
  CreateQuestionRequestDTO,
  JudgeProblemConfigDTO,
  ProgrammingLanguage,
  QuestionContent,
  QuestionType,
  UpdateQuestionRequestDTO,
  UpsertJudgeProblemConfigRequestDTO,
} from '@/apis/schema/assessment.dto'
import { adminAssessmentQuestionService } from '@/apis/services/admin-assessment-question.service'
import { adminAlgorithmProblemService } from '@/apis/services/admin-algorithm-problem.service'
import type { AlgorithmProblemDTO } from '@/apis/schema/algorithm-problem.dto'
import { adminJudgeProblemConfigService } from '@/apis/services/admin-judge-problem-config.service'
import { AxiosError } from 'axios'
import { isPresignedUploadApiError, usePresignedUpload } from '@/hooks/usePresignedUpload'
import { QuestionStatementPreview } from '@/components/Assessment/QuestionStatement'
import { buildPreviewStatement, type PreviewSourceValues } from './buildPreviewStatement'
import {
  hasJudgeDraftContent,
  mapJudgeConfigDraftToForm,
  missingCompleteJudgeDraftSourceFields,
  missingJudgeDraftSourceFields,
} from './judgeConfigDraft'
import CodeEditor from '@/components/CodeEditor'
import type { CodeEditorProps } from '@/components/CodeEditor'
import { formatTime, QUESTION_TYPE_LABELS } from '@/app/admin/assessment/judge/shared'
import AlgorithmSourceFields from './AlgorithmSourceFields'

export type DrawerMode = 'view' | 'edit' | 'create'
export { QUESTION_TYPE_LABELS }

interface FormListCodeEditorProps extends Omit<CodeEditorProps, 'language'> {
  languageFieldPath: (string | number)[]
}

function FormListCodeEditor({ languageFieldPath, ...rest }: FormListCodeEditorProps) {
  const language = Form.useWatch(languageFieldPath)
  return <CodeEditor {...rest} language={language} />
}

interface QuestionDrawerProps {
  open: boolean
  question: AssessmentQuestionDTO | null
  assessmentTimeId: number | null
  mode: DrawerMode
  onClose: () => void
  onSuccess: () => void
  onDelete: (item: AssessmentQuestionDTO) => void
  onEdit: () => void
  /** 题库模式：直接以 AlgorithmProblem 为编辑主体。 */
  problemMode?: boolean
}

interface JudgeStandardSolutionForm {
  language: ProgrammingLanguage
  source: string
  primarySolution?: boolean
}

interface JudgeTestcaseConfigForm {
  caseNo: number
  category: string
  generatorArgs: string
  weight: number
  hidden?: boolean
  sample?: boolean
  description?: string
}

interface FormValues {
  questionNo: number
  questionType: QuestionType
  title: string
  score: number
  attachmentId: number | null
  // File upload content
  fileContent: string
  // Single/Multiple choice content
  choiceContent: string
  options: string[]
  correctAnswer: number
  correctAnswers: number[]
  // Algorithm statement content
  algorithmContent: string
  inputDescription: string
  outputDescription: string
  constraints: string
  examples: { input: string; expectedOutput: string; explanation?: string }[]
  runTestCases: AlgorithmTestCase[]
  starterCodeTemplates: { language: ProgrammingLanguage; code: string }[]
  // Algorithm judge configuration
  generatorLanguage: ProgrammingLanguage
  generatorSource: string
  primaryStandardLanguage: ProgrammingLanguage
  benchmarkRepeatTimes: number
  marginMultiplier: number
  minExtraMs: number
  roundToMs: number
  standardSolutions: JudgeStandardSolutionForm[]
  testcases: JudgeTestcaseConfigForm[]
  confirmLanguage?: ProgrammingLanguage
  confirmTimeLimitMs: number | null
  confirmMemoryLimitKb: number | null
  confirmOutputLimitKb: number | null
  algorithmSourceMode: 'REFERENCE' | 'NEW' | 'FORK'
  sourceProblemId?: number
  problemScope: 'PRIVATE' | 'BANK'
}

/** QuestionType enum → 后端 Jackson @JsonSubTypes 小写 name */
const CONTENT_TYPE_MAP: Record<QuestionType, string> = {
  FILE_UPLOAD: 'file_upload',
  SINGLE_CHOICE: 'single_choice',
  MULTIPLE_CHOICE: 'multiple_choice',
  ALGORITHM: 'algorithm',
}

const QUESTION_TYPE_OPTIONS: { value: QuestionType; label: React.ReactNode }[] = [
  { value: 'FILE_UPLOAD', label: '文件上传' },
  { value: 'SINGLE_CHOICE', label: '单选题' },
  { value: 'MULTIPLE_CHOICE', label: '多选题' },
  {
    value: 'ALGORITHM',
    label: (
      <Space size={4}>
        算法题
        <Tag color="blue" style={{ marginInlineEnd: 0 }}>
          Beta
        </Tag>
      </Space>
    ),
  },
]

const PROGRAMMING_LANGUAGE_OPTIONS: { value: ProgrammingLanguage; label: string }[] = [
  { value: 'python', label: 'Python' },
  { value: 'c', label: 'C' },
  { value: 'cpp', label: 'C++' },
  { value: 'java', label: 'Java' },
  { value: 'javascript', label: 'JavaScript' },
]

const TESTCASE_CATEGORY_OPTIONS = [
  { value: 'SAMPLE', label: '样例' },
  { value: 'NORMAL', label: '常规' },
  { value: 'EDGE', label: '边界' },
  { value: 'EMPTY', label: '空数据' },
  { value: 'MINIMUM', label: '最小规模' },
  { value: 'MAXIMUM', label: '最大规模' },
  { value: 'LARGE', label: '长数据' },
  { value: 'RANDOM', label: '随机' },
  { value: 'WORST_CASE', label: '最坏情况' },
  { value: 'SPECIAL', label: '特殊构造' },
  { value: 'REGRESSION', label: '回归' },
]

const JUDGE_STATUS_LABELS: Record<string, { text: string; color: string }> = {
  DRAFT: { text: '草稿', color: 'default' },
  GENERATING: { text: '生成中', color: 'processing' },
  GENERATED: { text: '已生成', color: 'blue' },
  BENCHMARKING: { text: '测速中', color: 'processing' },
  READY: { text: '可判题', color: 'success' },
  FAILED: { text: '失败', color: 'error' },
}

const DEFAULT_FORM_VALUES: FormValues = {
  questionNo: 0,
  questionType: 'FILE_UPLOAD',
  title: '',
  score: 0,
  attachmentId: null,
  fileContent: '',
  choiceContent: '',
  options: [''],
  correctAnswer: -1,
  correctAnswers: [],
  algorithmContent: '',
  inputDescription: '',
  outputDescription: '',
  constraints: '',
  examples: [],
  runTestCases: [],
  starterCodeTemplates: [],
  generatorLanguage: 'python',
  generatorSource: '',
  primaryStandardLanguage: 'python',
  benchmarkRepeatTimes: 5,
  marginMultiplier: 1.2,
  minExtraMs: 50,
  roundToMs: 50,
  standardSolutions: [],
  testcases: [],
  confirmTimeLimitMs: null,
  confirmMemoryLimitKb: null,
  confirmOutputLimitKb: 1024,
  algorithmSourceMode: 'NEW',
  problemScope: 'PRIVATE',
}

const DEFAULT_GENERATOR_ARGS = '{\n  "n": 10\n}'

/** 抽屉 body 的滚动容器选择器（唯一的纵向滚动容器）。 */
const DRAWER_SCROLL_CONTAINER_SELECTOR = '.ant-drawer-body'

/** 表单用数组编辑语言模板，提交给后端时需要合并为 starterCode map。 */
function buildStarterCodeMap(templates: FormValues['starterCodeTemplates']) {
  return (templates || []).reduce<Record<string, string>>((acc, item) => {
    const language = item.language?.trim()
    if (language && item.code?.trim()) {
      acc[language] = item.code
    }
    return acc
  }, {})
}

/** 后端 starterCode map 转成 Form.List 可编辑的语言模板数组。 */
function parseStarterCodeTemplates(starterCode: unknown): FormValues['starterCodeTemplates'] {
  if (!starterCode || typeof starterCode !== 'object') return []

  return Object.entries(starterCode as Record<string, string>).map(([language, code]) => ({
    language: language as ProgrammingLanguage,
    code,
  }))
}

function problemToQuestion(problem: AlgorithmProblemDTO): AssessmentQuestionDTO {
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

/** correctAnswer 在表单中存的是选项索引(number)，提交时转为选项文本。 */
function buildContentFromForm(values: FormValues): QuestionContent | null {
  const type = CONTENT_TYPE_MAP[values.questionType]
  switch (values.questionType) {
    case 'FILE_UPLOAD':
      return { type, content: values.fileContent || '' } as QuestionContent
    case 'SINGLE_CHOICE':
      return {
        type,
        content: values.choiceContent || '',
        options: values.options || [],
        correctAnswer: values.options?.[values.correctAnswer] ?? '',
      } as QuestionContent
    case 'MULTIPLE_CHOICE':
      return {
        type,
        content: values.choiceContent || '',
        options: values.options || [],
        correctAnswers: (values.correctAnswers ?? [])
          .map((i) => values.options?.[i])
          .filter(Boolean) as string[],
      } as QuestionContent
    case 'ALGORITHM':
      return {
        type,
        content: values.algorithmContent || '',
        inputDescription: values.inputDescription || '',
        outputDescription: values.outputDescription || '',
        constraints: values.constraints || '',
        examples: values.examples || [],
        runTestCases: values.runTestCases || [],
        starterCode: buildStarterCodeMap(values.starterCodeTemplates),
      } as QuestionContent
    default:
      return null
  }
}

/** 后端 correctAnswer 是选项文本，转为表单用的索引。 */
function parseContentToForm(content: unknown, questionType: QuestionType): Partial<FormValues> {
  if (!content || typeof content !== 'object') return {}

  const c = content as Record<string, unknown>
  switch (questionType) {
    case 'FILE_UPLOAD':
      return { fileContent: (c.content as string) || '' }
    case 'SINGLE_CHOICE': {
      const options = (c.options as string[]) || ['']
      const correctText = c.correctAnswer as string
      const correctIndex = correctText ? options.indexOf(correctText) : -1
      return {
        choiceContent: (c.content as string) || '',
        options,
        correctAnswer: correctIndex >= 0 ? correctIndex : -1,
      }
    }
    case 'MULTIPLE_CHOICE': {
      const options = (c.options as string[]) || ['']
      const correctTexts = (c.correctAnswers as string[]) || []
      const correctIndices = correctTexts
        .map((text: string) => options.indexOf(text))
        .filter((i: number) => i >= 0)
      return {
        choiceContent: (c.content as string) || '',
        options,
        correctAnswers: correctIndices,
      }
    }
    case 'ALGORITHM':
      return {
        algorithmContent: (c.content as string) || '',
        inputDescription: (c.inputDescription as string) || '',
        outputDescription: (c.outputDescription as string) || '',
        constraints: (c.constraints as string) || '',
        examples: (c.examples as FormValues['examples']) || [],
        runTestCases: (c.runTestCases as AlgorithmTestCase[]) || [],
        starterCodeTemplates: parseStarterCodeTemplates(c.starterCode),
      }
    default:
      return {}
  }
}

/** 将接口返回的 JSON 参数转成可编辑的格式化 JSON 字符串。 */
function stringifyJsonForForm(value: unknown) {
  if (value === null || value === undefined) return '{}'
  try {
    return JSON.stringify(value, null, 2)
  } catch {
    return '{}'
  }
}

/** 判题配置元数据回填；源码随 DTO 返回。 */
function parseJudgeConfigToForm(config: JudgeProblemConfigDTO): Partial<FormValues> {
  return {
    generatorLanguage: config.generatorLanguage,
    generatorSource: config.generatorSource || '',
    primaryStandardLanguage: config.primaryStandardLanguage,
    benchmarkRepeatTimes: config.benchmarkRepeatTimes,
    marginMultiplier: config.marginMultiplier,
    minExtraMs: config.minExtraMs,
    roundToMs: config.roundToMs,
    standardSolutions: config.standardSolutions.map((solution) => ({
      language: solution.language,
      source: solution.source || '',
      primarySolution: solution.primarySolution,
    })),
    testcases: config.testcases.map((testcase) => ({
      caseNo: testcase.caseNo,
      category: testcase.category,
      generatorArgs: stringifyJsonForForm(testcase.generatorArgs),
      weight: testcase.weight,
      hidden: testcase.hidden,
      sample: testcase.sample,
      description: testcase.description || '',
    })),
  }
}

/** 判断本次保存是否包含可提交的新判题源码配置。 */
function shouldUpsertJudgeConfig(values: FormValues) {
  return Boolean(
    values.generatorSource?.trim() ||
    (values.standardSolutions || []).some((solution) => solution.source?.trim())
  )
}

/** 构建判题配置请求，并校验 generatorArgs 是合法 JSON。 */
function buildJudgeConfigRequest(values: FormValues): UpsertJudgeProblemConfigRequestDTO {
  const testcases = (values.testcases || []).map((testcase, index) => {
    let generatorArgs: unknown = {}
    try {
      generatorArgs = testcase.generatorArgs?.trim() ? JSON.parse(testcase.generatorArgs) : {}
    } catch {
      throw new Error(`第 ${index + 1} 个测试用例的 generator 参数不是合法 JSON`)
    }

    return {
      caseNo: testcase.caseNo,
      category: testcase.category,
      generatorArgs,
      weight: testcase.weight,
      hidden: testcase.hidden ?? true,
      sample: testcase.sample ?? false,
      description: testcase.description || null,
    }
  })

  return {
    generatorLanguage: values.generatorLanguage,
    generatorSource: values.generatorSource,
    primaryStandardLanguage: values.primaryStandardLanguage,
    benchmarkRepeatTimes: values.benchmarkRepeatTimes,
    marginMultiplier: values.marginMultiplier,
    minExtraMs: values.minExtraMs,
    roundToMs: values.roundToMs,
    standardSolutions: (values.standardSolutions || []).map((solution) => ({
      language: solution.language,
      source: solution.source,
      primarySolution: solution.language === values.primaryStandardLanguage,
    })),
    testcases,
  }
}

/** 状态标签渲染。 */
function renderJudgeStatus(status?: string | null) {
  if (!status) return <Tag>未配置</Tag>
  const option = JUDGE_STATUS_LABELS[status] || { text: status, color: 'default' }
  return <Tag color={option.color}>{option.text}</Tag>
}

/** 右侧预览延后追赶表单值：左侧输入保持同步响应，右侧不阻塞击键。 */
function DeferredStatementPreview({
  statement,
}: {
  statement: ReturnType<typeof buildPreviewStatement>
}) {
  const deferred = useDeferredValue(statement)
  return <QuestionStatementPreview statement={deferred} />
}

export default function QuestionDrawer({
  open,
  question,
  assessmentTimeId,
  mode,
  onClose,
  onSuccess,
  onDelete,
  onEdit,
  problemMode = false,
}: QuestionDrawerProps) {
  const { message: messageApi } = App.useApp()
  const [form] = Form.useForm<FormValues>()
  /**
   * `<Form ref>` 的回调拿到的是 antd 的 FormRef（form 实例 + `nativeElement`）。
   * 这里只存住原生 `<form>` 节点，用来向上找抽屉的滚动容器。
   */
  const formNativeElementRef = useRef<HTMLElement | null>(null)
  const attachFormRef = useCallback((instance: { nativeElement?: HTMLElement } | null) => {
    formNativeElementRef.current = instance?.nativeElement ?? null
  }, [])
  const screens = Grid.useBreakpoint()
  const [judgeConfig, setJudgeConfig] = useState<JudgeProblemConfigDTO | null>(null)
  const [judgeConfigLoading, setJudgeConfigLoading] = useState(false)
  const [aiDraftLoading, setAiDraftLoading] = useState(false)
  const [aiDraftStage, setAiDraftStage] = useState<'recommend' | 'generate' | null>(null)
  const [constraintsModalOpen, setConstraintsModalOpen] = useState(false)
  const [recommendedConstraints, setRecommendedConstraints] = useState('')
  const aiOperationRef = useRef(0)
  /** 窄视口下「编辑 / 预览」二选一 */
  const [mobilePane, setMobilePane] = useState<'edit' | 'preview'>('edit')

  const isViewMode = mode === 'view'
  const isCreateMode = mode === 'create'
  const algorithmSourceModeValue = Form.useWatch('algorithmSourceMode', form)
  const isReferenceCreation = isCreateMode && algorithmSourceModeValue === 'REFERENCE'
  const isAlgorithmReadOnly = Boolean(
    isReferenceCreation ||
    (!isCreateMode &&
      question?.questionType === 'ALGORITHM' &&
      judgeConfig?.status === 'READY' &&
      (problemMode ? (question.referenceCount ?? 0) > 0 : true))
  )
  const currentAlgorithmId = question ? (question.algorithmProblemId ?? question.id) : null
  const getJudgeConfig = (id: number) =>
    problemMode
      ? adminJudgeProblemConfigService.getProblem(id)
      : adminJudgeProblemConfigService.get(id)
  const upsertJudgeConfig = (id: number, payload: UpsertJudgeProblemConfigRequestDTO) =>
    problemMode
      ? adminJudgeProblemConfigService.upsertProblem(id, payload)
      : adminJudgeProblemConfigService.upsert(id, payload)

  /**
   * 把抽屉 body 的滚动位置复位到顶部。
   *
   * body 是唯一滚动容器，切 tab 后如果不复位，会从一个长 tab 的中段直接
   * 落到新 tab 的中段，看起来像内容缺失。容器通过 Form 的 DOM 向上找最近的
   * `.ant-drawer-body`，不用全局 query，避免多抽屉并存时认错容器。
   */
  const resetDrawerScroll = () => {
    const scroller = formNativeElementRef.current?.closest(DRAWER_SCROLL_CONTAINER_SELECTOR)
    if (scroller instanceof HTMLElement) {
      scroller.scrollTo({ top: 0 })
    }
  }
  const questionTypeValue = Form.useWatch('questionType', form)

  // 关闭抽屉、切换题目或题型后，使尚未完成的 AI 请求失去回填资格。
  useEffect(() => {
    aiOperationRef.current += 1
    setAiDraftLoading(false)
    setAiDraftStage(null)
    setConstraintsModalOpen(false)
    setRecommendedConstraints('')
  }, [open, question?.id, mode, questionTypeValue])

  const attachmentIdValue = Form.useWatch('attachmentId', form)
  const optionsValue = Form.useWatch('options', form)
  const generatorLanguage = Form.useWatch('generatorLanguage', form)
  const generatorSourceValue = Form.useWatch('generatorSource', form)
  const examplesValue = Form.useWatch('examples', form)
  const runTestCasesValue = Form.useWatch('runTestCases', form)
  const testcasesValue = Form.useWatch('testcases', form)
  const hasAiDraftContent = hasJudgeDraftContent({
    examples: examplesValue,
    runTestCases: runTestCasesValue,
    generatorSource: generatorSourceValue,
    testcases: testcasesValue,
  })

  /** 按当前语言回填已确认限制；未确认时使用 benchmark 建议值或宽松默认值。 */
  const applyLanguageLimitForm = useCallback(
    (config: JudgeProblemConfigDTO, language?: ProgrammingLanguage) => {
      const solutions = config.standardSolutions
      const currentLanguage = language ?? form.getFieldValue('confirmLanguage')
      const selectedLanguage = solutions.some((solution) => solution.language === currentLanguage)
        ? currentLanguage
        : solutions[0]?.language
      const solution = solutions.find((item) => item.language === selectedLanguage)
      const confirmedLimit = config.languageLimits?.find(
        (limit) => limit.language === selectedLanguage && limit.confirmed
      )

      form.setFieldsValue({
        confirmLanguage: selectedLanguage,
        confirmTimeLimitMs: confirmedLimit?.timeLimitMs ?? solution?.suggestedTimeLimitMs ?? 5000,
        confirmMemoryLimitKb: confirmedLimit?.memoryLimitKb ?? solution?.peakMemoryKb ?? 262144,
        confirmOutputLimitKb: confirmedLimit?.outputLimitKb ?? 1024,
      })
    },
    [form]
  )

  // Populate form on open.
  useEffect(() => {
    if (!open) return
    setJudgeConfig(null)

    if (isCreateMode) {
      form.setFieldsValue({
        ...DEFAULT_FORM_VALUES,
        questionType: problemMode ? 'ALGORITHM' : DEFAULT_FORM_VALUES.questionType,
      })
    } else if (question) {
      const contentFields = parseContentToForm(question.content, question.questionType)
      form.setFieldsValue({
        ...DEFAULT_FORM_VALUES,
        questionNo: question.questionNo,
        questionType: question.questionType,
        title: question.title,
        score: question.score,
        attachmentId: question.attachmentId,
        ...contentFields,
      })
    }
  }, [open, question, form, isCreateMode])

  // Load algorithm judge config after the base question has been loaded.
  useEffect(() => {
    if (!open || !question || question.questionType !== 'ALGORITHM' || !currentAlgorithmId) return

    let cancelled = false
    setJudgeConfigLoading(true)
    getJudgeConfig(currentAlgorithmId)
      .then((res) => {
        if (cancelled) return
        if (res.code >= 400 || !res.data) {
          setJudgeConfig(null)
          return
        }
        setJudgeConfig(res.data)
        form.setFieldsValue(parseJudgeConfigToForm(res.data))
        applyLanguageLimitForm(res.data)
      })
      .catch(() => {
        if (!cancelled) setJudgeConfig(null)
      })
      .finally(() => {
        if (!cancelled) setJudgeConfigLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [open, question, form, applyLanguageLimitForm, currentAlgorithmId, problemMode])

  // Reset content fields when type changes.
  useEffect(() => {
    if (!open || isViewMode) return
    const currentType = form.getFieldValue('questionType')
    if (currentType && questionTypeValue && currentType !== questionTypeValue) {
      setJudgeConfig(null)
      form.setFieldsValue({
        fileContent: '',
        choiceContent: '',
        options: [''],
        correctAnswer: -1,
        correctAnswers: [],
        algorithmContent: '',
        inputDescription: '',
        outputDescription: '',
        constraints: '',
        examples: [],
        runTestCases: [],
        starterCodeTemplates: [],
        generatorLanguage: 'python',
        generatorSource: '',
        primaryStandardLanguage: 'python',
        benchmarkRepeatTimes: 5,
        marginMultiplier: 1.2,
        minExtraMs: 50,
        roundToMs: 50,
        standardSolutions: [],
        testcases: [],
        confirmLanguage: undefined,
        confirmTimeLimitMs: null,
        confirmMemoryLimitKb: null,
        confirmOutputLimitKb: 1024,
      })
    }
  }, [questionTypeValue, form, open, isViewMode])

  const refreshJudgeConfig = async (questionId: number) => {
    setJudgeConfigLoading(true)
    try {
      const res = await getJudgeConfig(questionId)
      if (res.code >= 400 || !res.data) {
        setJudgeConfig(null)
        return
      }
      setJudgeConfig(res.data)
      form.setFieldsValue(parseJudgeConfigToForm(res.data))
      applyLanguageLimitForm(res.data)
    } finally {
      setJudgeConfigLoading(false)
    }
  }

  const saveQuestion = async (values: FormValues) => {
    if (!problemMode && !assessmentTimeId) return null
    const content = buildContentFromForm(values)

    if (problemMode) {
      if (isAlgorithmReadOnly) return question
      if (!content || content.type !== 'algorithm') return null
      if (isCreateMode) {
        const res = await adminAlgorithmProblemService.create({
          title: values.title,
          content,
          scope: values.problemScope,
        })
        return res.data ? problemToQuestion(res.data) : null
      }
      if (!question) return null
      const res = await adminAlgorithmProblemService.update(currentAlgorithmId!, {
        title: values.title,
        content,
      })
      return res.data ? problemToQuestion(res.data) : question
    }

    if (isCreateMode) {
      const payload: CreateQuestionRequestDTO = {
        assessmentTimeId: assessmentTimeId!,
        questionNo: values.questionNo,
        questionType: values.questionType,
        title: values.title,
        score: values.score,
        content,
        attachmentId: values.attachmentId || null,
        algorithmSourceMode: values.algorithmSourceMode,
        algorithmProblemId:
          values.algorithmSourceMode === 'REFERENCE' ? values.sourceProblemId : undefined,
        sourceProblemId: values.algorithmSourceMode === 'FORK' ? values.sourceProblemId : undefined,
        problemScope: values.problemScope,
      }
      const res = await adminAssessmentQuestionService.create(payload)
      return res.data || null
    }

    if (!question) return null
    const payload: UpdateQuestionRequestDTO = {
      questionNo: values.questionNo,
      questionType: values.questionType,
      title: isAlgorithmReadOnly ? undefined : values.title,
      score: values.score,
      content: isAlgorithmReadOnly ? undefined : content,
      attachmentId: values.attachmentId || null,
    }
    const res = await adminAssessmentQuestionService.update(question.id, payload)
    return res.data || question
  }

  const saveJudgeConfigIfNeeded = async (
    savedQuestion: AssessmentQuestionDTO,
    values: FormValues,
    requireConfig: boolean
  ) => {
    if (values.questionType !== 'ALGORITHM' || isAlgorithmReadOnly) return

    if (!shouldUpsertJudgeConfig(values)) {
      if (requireConfig && !judgeConfig) {
        throw new Error('请先填写 generator 源码和标准解源码，再生成测试数据')
      }
      return
    }

    const payload = buildJudgeConfigRequest(values)
    const res = await upsertJudgeConfig(
      savedQuestion.algorithmProblemId ?? savedQuestion.id,
      payload
    )
    if (res.data) {
      setJudgeConfig(res.data)
      form.setFieldsValue(parseJudgeConfigToForm(res.data))
      applyLanguageLimitForm(res.data)
    }
  }

  const handleSubmit = async (generateAfterSave = false) => {
    try {
      const values = await form.validateFields()
      const savedQuestion = await saveQuestion(values)
      if (!savedQuestion) return

      await saveJudgeConfigIfNeeded(savedQuestion, values, generateAfterSave)
      if (generateAfterSave && values.questionType === 'ALGORITHM') {
        if (problemMode) {
          await adminJudgeProblemConfigService.requestProblemGeneration(
            savedQuestion.algorithmProblemId ?? savedQuestion.id
          )
        } else {
          await adminJudgeProblemConfigService.requestGeneration(savedQuestion.id)
        }
        await refreshJudgeConfig(savedQuestion.algorithmProblemId ?? savedQuestion.id)
        messageApi.success('已保存并提交测试数据生成任务')
      } else {
        messageApi.success(isCreateMode ? '创建成功' : '更新成功')
      }
      onSuccess()
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return
      if (err instanceof Error && !(err instanceof AxiosError)) {
        messageApi.error(err.message)
      }
    }
  }

  const handleConfirmLanguageLimit = async () => {
    if (!question) return
    try {
      const values = await form.validateFields([
        'confirmLanguage',
        'confirmTimeLimitMs',
        'confirmMemoryLimitKb',
        'confirmOutputLimitKb',
      ])
      if (!values.confirmLanguage) {
        throw new Error('请选择要确认的语言')
      }
      if (
        values.confirmTimeLimitMs == null ||
        values.confirmMemoryLimitKb == null ||
        values.confirmOutputLimitKb == null
      ) {
        throw new Error('请填写完整的资源限制')
      }
      await (problemMode
        ? adminJudgeProblemConfigService.confirmProblemLanguageLimit(
            currentAlgorithmId!,
            values.confirmLanguage,
            {
              timeLimitMs: values.confirmTimeLimitMs,
              memoryLimitKb: values.confirmMemoryLimitKb,
              outputLimitKb: values.confirmOutputLimitKb,
            }
          )
        : adminJudgeProblemConfigService.confirmLanguageLimit(
            currentAlgorithmId!,
            values.confirmLanguage,
            {
              timeLimitMs: values.confirmTimeLimitMs,
              memoryLimitKb: values.confirmMemoryLimitKb,
              outputLimitKb: values.confirmOutputLimitKb,
            }
          ))
      messageApi.success('资源限制已确认')
      await refreshJudgeConfig(currentAlgorithmId!)
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'errorFields' in err) return
      if (err instanceof Error && !(err instanceof AxiosError)) {
        messageApi.error(err.message)
      }
    }
  }

  const showAiDraftError = (err: unknown, fallback: string) => {
    const msg =
      err instanceof Error
        ? err.message
        : (err as { response?: { data?: { msg?: string } } })?.response?.data?.msg
    messageApi.error(msg || fallback)
  }

  /** 使用已填写或刚确认的范围生成完整草稿，仅在响应完整有效后原子回填。 */
  const generateCompleteAiDraft = async (values: FormValues, constraints = values.constraints) => {
    const sourceValues = { ...values, constraints }
    const missingFields = missingCompleteJudgeDraftSourceFields(sourceValues)
    if (missingFields.length > 0) {
      messageApi.error(`请先填写：${missingFields.join('、')}`)
      return
    }

    const operation = ++aiOperationRef.current
    setAiDraftLoading(true)
    setAiDraftStage('generate')
    try {
      const draft = await adminJudgeProblemConfigService.generateDraft({
        content: sourceValues.algorithmContent,
        inputDescription: sourceValues.inputDescription,
        outputDescription: sourceValues.outputDescription,
        constraints,
      })
      const patch = mapJudgeConfigDraftToForm(draft)
      if (operation !== aiOperationRef.current) return
      form.setFieldsValue(patch)
      setConstraintsModalOpen(false)
      setRecommendedConstraints('')
      messageApi.success(
        `已生成 ${patch.examples.length} 个书面用例、${patch.runTestCases.length} 个默认运行用例和 ${patch.testcases.length} 个正式用例配置，请检查后保存`
      )
    } catch (err: unknown) {
      if (operation !== aiOperationRef.current) return
      setConstraintsModalOpen(false)
      showAiDraftError(err, 'AI 生成失败，请稍后重试')
    } finally {
      if (operation === aiOperationRef.current) {
        setAiDraftLoading(false)
        setAiDraftStage(null)
      }
    }
  }

  const handleGenerateAiDraft = async () => {
    if (aiDraftLoading) return
    const values = form.getFieldsValue(true)
    const missingFields = missingJudgeDraftSourceFields(values)
    if (missingFields.length > 0) {
      messageApi.error(`请先填写：${missingFields.join('、')}`)
      return
    }

    if (values.constraints?.trim()) {
      await generateCompleteAiDraft(values)
      return
    }

    const operation = ++aiOperationRef.current
    setAiDraftLoading(true)
    setAiDraftStage('recommend')
    try {
      const recommendation = await adminJudgeProblemConfigService.recommendConstraints({
        content: values.algorithmContent,
        inputDescription: values.inputDescription,
        outputDescription: values.outputDescription,
      })
      if (operation !== aiOperationRef.current) return
      if (typeof recommendation.constraints !== 'string' || !recommendation.constraints.trim()) {
        throw new Error('AI 返回的数据范围为空或格式无效')
      }
      setRecommendedConstraints(recommendation.constraints)
      setConstraintsModalOpen(true)
    } catch (err: unknown) {
      if (operation === aiOperationRef.current) {
        showAiDraftError(err, 'AI 数据范围推荐失败，请稍后重试')
      }
    } finally {
      if (operation === aiOperationRef.current) {
        setAiDraftLoading(false)
        setAiDraftStage(null)
      }
    }
  }

  const handleCancelConstraintsRecommendation = () => {
    if (aiDraftStage === 'generate') return
    setConstraintsModalOpen(false)
    setRecommendedConstraints('')
  }

  const handleConfirmConstraintsRecommendation = async () => {
    const constraints = recommendedConstraints.trim()
    if (aiDraftLoading || !constraints) return
    // 保存用户编辑后的确切文本；第二阶段不读取推荐前的空表单值。
    form.setFieldsValue({ constraints })
    await generateCompleteAiDraft(form.getFieldsValue(true), constraints)
  }

  const { upload } = usePresignedUpload()

  const handleUpload = async (file: File) => {
    try {
      const fileId = await upload(file, 'ASSESSMENT_ATTACHMENT')
      if (fileId != null) {
        form.setFieldsValue({ attachmentId: fileId })
        messageApi.success('附件上传成功')
      }
    } catch (error) {
      if (!isPresignedUploadApiError(error)) {
        messageApi.error('附件上传失败')
      }
    }
    return false
  }

  const drawerTitle = useMemo(() => {
    if (isCreateMode) return '新增考题'
    if (mode === 'edit') return '编辑考题'
    return '考题详情'
  }, [mode, isCreateMode])

  const drawerWidth = !screens.md ? '100vw' : isViewMode ? 500 : 'min(1120px, calc(100vw - 48px))'

  /**
   * 题干字段：左列只放纯编辑控件，不再自带内嵌预览 ——
   * 预览统一由右列按考生端版式渲染，避免「框里再套一个左右分栏」的碎片化。
   */
  const renderStemField = (
    name: 'fileContent' | 'choiceContent' | 'algorithmContent',
    minRows: number,
    placeholder: string
  ) => (
    <Form.Item name={name} label="题干">
      {/* 自动增高：Markdown 越写越长时编辑区随之变长（封顶后框内滚动），
          不再被固定 rows 锁死在小窗口里 */}
      <Input.TextArea
        autoSize={{ minRows, maxRows: 40 }}
        placeholder={placeholder}
        disabled={isViewMode}
      />
    </Form.Item>
  )

  /**
   * 算法题题面补充字段（输入说明 / 输出说明 / 数据范围）。
   *
   * 与 renderStemField 结构对称：编辑态实时预览 Markdown，查看态直接输出渲染结果，
   * 不留下被 disabled 的空输入框。默认 3 行起步，内容变长时自动增高。
   */
  const renderStatementField = (
    name: 'inputDescription' | 'outputDescription' | 'constraints',
    label: string,
    placeholder: string
  ) => (
    <Form.Item name={name} label={label}>
      <Input.TextArea
        autoSize={{ minRows: 3, maxRows: 20 }}
        placeholder={placeholder}
        disabled={isViewMode || (name === 'constraints' && aiDraftStage === 'generate')}
      />
    </Form.Item>
  )

  const renderAlgorithmTestCases = (
    name: 'examples' | 'runTestCases',
    label: string,
    buttonText: string,
    includeExplanation = false
  ) => (
    <Form.List name={name}>
      {(fields, { add, remove }) => (
        <>
          <div className="flex items-center justify-between mb-2">
            <span className="text-white/50 text-sm">{label}</span>
            {!isViewMode && (
              <Button
                type="dashed"
                size="small"
                onClick={() => add({ input: '', expectedOutput: '' })}
                icon={<PlusOutlined />}
              >
                {buttonText}
              </Button>
            )}
          </div>
          {fields.map((field) => (
            <div key={field.key} className="mb-3">
              <div className="flex gap-2">
                <Form.Item
                  name={[field.name, 'input']}
                  label="输入"
                  rules={[{ required: true, message: '请输入输入' }]}
                  className="flex-1 mb-0"
                >
                  <Input.TextArea rows={2} placeholder="输入" disabled={isViewMode} />
                </Form.Item>
                <Form.Item
                  name={[field.name, 'expectedOutput']}
                  label="期望输出"
                  rules={[{ required: true, message: '请输入期望输出' }]}
                  className="flex-1 mb-0"
                >
                  <Input.TextArea rows={2} placeholder="期望输出" disabled={isViewMode} />
                </Form.Item>
                {!isViewMode && (
                  <Button
                    type="text"
                    danger
                    icon={<MinusCircleOutlined />}
                    onClick={() => remove(field.name)}
                    className="mt-7"
                  />
                )}
              </div>
              {includeExplanation && (
                <Form.Item name={[field.name, 'explanation']} label="样例说明" className="mt-2">
                  <Input.TextArea
                    autoSize={{ minRows: 2, maxRows: 12 }}
                    placeholder="可选，支持 Markdown 与 LaTeX 公式"
                    disabled={isViewMode}
                  />
                </Form.Item>
              )}
            </div>
          ))}
        </>
      )}
    </Form.List>
  )

  const renderAlgorithmStatementFields = () => (
    <>
      {renderStemField('algorithmContent', 16, '输入题目描述，支持 Markdown')}
      {renderStatementField(
        'inputDescription',
        '输入说明',
        '描述标准输入格式，支持 Markdown 与公式'
      )}
      {renderStatementField(
        'outputDescription',
        '输出说明',
        '描述标准输出格式，支持 Markdown 与公式'
      )}
      {renderStatementField('constraints', '数据范围', '描述数据范围和约束，支持 Markdown 与公式')}
      {renderAlgorithmTestCases('examples', '题面样例', '添加样例', true)}
      {renderAlgorithmTestCases('runTestCases', '默认运行用例', '添加默认运行用例')}
      <Form.List name="starterCodeTemplates">
        {(fields, { add, remove }) => (
          <>
            <div className="flex items-center justify-between mb-2">
              <span className="text-white/50 text-sm">语言模板</span>
              {!isAlgorithmReadOnly && (
                <Button
                  type="dashed"
                  size="small"
                  onClick={() => add({ language: 'python', code: '' })}
                  icon={<PlusOutlined />}
                >
                  添加语言模板
                </Button>
              )}
            </div>
            {fields.map((field) => (
              <div key={field.key} className="mb-3">
                <div className="flex gap-2 items-start">
                  <Form.Item
                    name={[field.name, 'language']}
                    label="语言"
                    rules={[{ required: true, message: '请选择语言' }]}
                    className="w-44 mb-0"
                  >
                    <Select options={PROGRAMMING_LANGUAGE_OPTIONS} disabled={isAlgorithmReadOnly} />
                  </Form.Item>
                  <Form.Item
                    name={[field.name, 'code']}
                    label="模板代码"
                    rules={[{ required: true, message: '请输入模板代码' }]}
                    className="flex-1 mb-0"
                  >
                    <FormListCodeEditor
                      languageFieldPath={['starterCodeTemplates', field.name, 'language']}
                      readOnly={isAlgorithmReadOnly}
                      height={260}
                      placeholder="输入该语言的初始代码"
                    />
                  </Form.Item>
                  {!isAlgorithmReadOnly && (
                    <Button
                      type="text"
                      danger
                      icon={<MinusCircleOutlined />}
                      onClick={() => remove(field.name)}
                      className="mt-7"
                    />
                  )}
                </div>
              </div>
            ))}
          </>
        )}
      </Form.List>
    </>
  )

  const renderAiDraftButton = () => {
    const button = (
      <Button
        size="small"
        type="primary"
        ghost
        icon={<SignatureOutlined />}
        loading={aiDraftLoading}
        onClick={hasAiDraftContent ? undefined : handleGenerateAiDraft}
      >
        AI 补全用例配置
      </Button>
    )
    if (!hasAiDraftContent) return button
    return (
      <Popconfirm
        title="重新生成将覆盖现有草稿"
        description="将覆盖书面用例、默认运行用例、Generator 和正式用例配置，标准解保持不变。"
        okText="继续生成"
        cancelText="取消"
        onConfirm={handleGenerateAiDraft}
      >
        {button}
      </Popconfirm>
    )
  }

  const renderJudgeConfigFields = () => (
    <>
      <div className="mb-4 flex items-center gap-2">
        <span className="text-white/50 text-sm">配置状态</span>
        {renderJudgeStatus(judgeConfig?.status)}
        {question && (
          <Button
            size="small"
            icon={<ReloadOutlined />}
            loading={judgeConfigLoading}
            onClick={() => refreshJudgeConfig(question.id)}
          >
            刷新
          </Button>
        )}
        {!isAlgorithmReadOnly && <div className="ml-auto">{renderAiDraftButton()}</div>}
      </div>
      {judgeConfig && !isAlgorithmReadOnly && (
        <Alert
          className="mb-4"
          type="info"
          showIcon
          message="已有判题配置已回显源码；直接修改 generator 或标准解后保存即可替换。"
        />
      )}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <Form.Item
          name="generatorLanguage"
          label="Generator 语言"
          rules={[{ required: true, message: '请选择 generator 语言' }]}
        >
          <Select options={PROGRAMMING_LANGUAGE_OPTIONS} disabled={isAlgorithmReadOnly} />
        </Form.Item>
        <Form.Item
          name="primaryStandardLanguage"
          label="主标准解语言"
          rules={[{ required: true, message: '请选择主标准解语言' }]}
        >
          <Select options={PROGRAMMING_LANGUAGE_OPTIONS} disabled={isAlgorithmReadOnly} />
        </Form.Item>
      </div>
      <Form.Item name="generatorSource" label="Generator 源码">
        <CodeEditor
          language={generatorLanguage}
          readOnly={isAlgorithmReadOnly}
          height={300}
          placeholder="输入用于生成测试数据的 generator 源码"
        />
      </Form.Item>
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <Form.Item
          name="benchmarkRepeatTimes"
          label="测速次数"
          rules={[{ required: true, message: '请输入测速次数' }]}
        >
          <InputNumber min={1} className="w-full" disabled={isAlgorithmReadOnly} />
        </Form.Item>
        <Form.Item
          name="marginMultiplier"
          label="限时倍率"
          rules={[{ required: true, message: '请输入限时倍率' }]}
        >
          <InputNumber min={1} step={0.1} className="w-full" disabled={isAlgorithmReadOnly} />
        </Form.Item>
        <Form.Item
          name="minExtraMs"
          label="最小额外毫秒"
          rules={[{ required: true, message: '请输入最小额外毫秒' }]}
        >
          <InputNumber min={0} className="w-full" disabled={isAlgorithmReadOnly} />
        </Form.Item>
        <Form.Item
          name="roundToMs"
          label="取整粒度(ms)"
          rules={[{ required: true, message: '请输入取整粒度' }]}
        >
          <InputNumber min={1} className="w-full" disabled={isAlgorithmReadOnly} />
        </Form.Item>
      </div>
      <Form.List name="standardSolutions">
        {(fields, { add, remove }) => (
          <>
            <div className="flex items-center justify-between mb-2">
              <span className="text-white/50 text-sm">标准解源码</span>
              {!isAlgorithmReadOnly && (
                <Button
                  type="dashed"
                  size="small"
                  onClick={() => add({ language: 'python', source: '', primarySolution: false })}
                  icon={<PlusOutlined />}
                >
                  添加标准解
                </Button>
              )}
            </div>
            {fields.map((field) => (
              <div key={field.key} className="mb-3">
                <div className="flex gap-2 items-start">
                  <Form.Item
                    name={[field.name, 'language']}
                    label="语言"
                    rules={[{ required: true, message: '请选择语言' }]}
                    className="w-44 mb-0"
                  >
                    <Select options={PROGRAMMING_LANGUAGE_OPTIONS} disabled={isAlgorithmReadOnly} />
                  </Form.Item>
                  <Form.Item
                    name={[field.name, 'source']}
                    label="标准解源码"
                    className="flex-1 mb-0"
                  >
                    <FormListCodeEditor
                      languageFieldPath={['standardSolutions', field.name, 'language']}
                      readOnly={isAlgorithmReadOnly}
                      height={260}
                      placeholder="输入该语言标准解源码"
                    />
                  </Form.Item>
                  {!isAlgorithmReadOnly && (
                    <Button
                      type="text"
                      danger
                      icon={<MinusCircleOutlined />}
                      onClick={() => remove(field.name)}
                      className="mt-7"
                    />
                  )}
                </div>
              </div>
            ))}
          </>
        )}
      </Form.List>
      <Form.List name="testcases">
        {(fields, { add, remove }) => (
          <>
            <div className="flex items-center justify-between mb-2">
              <span className="text-white/50 text-sm">测试用例生成配置</span>
              {!isAlgorithmReadOnly && (
                <Button
                  type="dashed"
                  size="small"
                  onClick={() =>
                    add({
                      caseNo: fields.length + 1,
                      category: 'NORMAL',
                      generatorArgs: DEFAULT_GENERATOR_ARGS,
                      weight: 1,
                      hidden: true,
                      sample: false,
                      description: '',
                    })
                  }
                  icon={<PlusOutlined />}
                >
                  添加用例配置
                </Button>
              )}
            </div>
            {fields.map((field) => (
              <div key={field.key} className="mb-4 border border-white/10 rounded-md p-3">
                <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
                  <Form.Item
                    name={[field.name, 'caseNo']}
                    label="序号"
                    rules={[{ required: true, message: '请输入序号' }]}
                    className="mb-0"
                  >
                    <InputNumber min={1} className="w-full" disabled={isAlgorithmReadOnly} />
                  </Form.Item>
                  <Form.Item
                    name={[field.name, 'category']}
                    label="分类"
                    rules={[{ required: true, message: '请选择分类' }]}
                    className="mb-0"
                  >
                    <Select options={TESTCASE_CATEGORY_OPTIONS} disabled={isAlgorithmReadOnly} />
                  </Form.Item>
                  <Form.Item
                    name={[field.name, 'weight']}
                    label="权重"
                    rules={[{ required: true, message: '请输入权重' }]}
                    className="mb-0"
                  >
                    <InputNumber
                      min={0}
                      step={0.5}
                      className="w-full"
                      disabled={isAlgorithmReadOnly}
                    />
                  </Form.Item>
                  <div className="flex items-end gap-3">
                    <Form.Item
                      name={[field.name, 'hidden']}
                      valuePropName="checked"
                      className="mb-0"
                    >
                      <Checkbox disabled={isAlgorithmReadOnly}>隐藏</Checkbox>
                    </Form.Item>
                    <Form.Item
                      name={[field.name, 'sample']}
                      valuePropName="checked"
                      className="mb-0"
                    >
                      <Checkbox disabled={isAlgorithmReadOnly}>样例</Checkbox>
                    </Form.Item>
                    {!isAlgorithmReadOnly && (
                      <Button
                        type="text"
                        danger
                        icon={<MinusCircleOutlined />}
                        onClick={() => remove(field.name)}
                      />
                    )}
                  </div>
                </div>
                <Form.Item
                  name={[field.name, 'generatorArgs']}
                  label="Generator 参数 JSON"
                  className="mt-3"
                  rules={[{ required: true, message: '请输入 generator 参数 JSON' }]}
                >
                  <Input.TextArea
                    rows={5}
                    placeholder={DEFAULT_GENERATOR_ARGS}
                    disabled={isAlgorithmReadOnly}
                  />
                </Form.Item>
                <Form.Item name={[field.name, 'description']} label="说明" className="mb-0">
                  <Input placeholder="说明该测试用例覆盖的场景" disabled={isAlgorithmReadOnly} />
                </Form.Item>
              </div>
            ))}
          </>
        )}
      </Form.List>
    </>
  )

  const renderLanguageLimitFields = () => (
    <>
      <div className="mb-4 flex items-center gap-2">
        <span className="text-white/50 text-sm">配置状态</span>
        {renderJudgeStatus(judgeConfig?.status)}
      </div>
      {!judgeConfig ? (
        <Alert type="warning" showIcon message="当前算法题尚未保存判题配置。" />
      ) : (
        <>
          <div className="text-white/50 text-sm mb-2">语言资源限制</div>
          {(judgeConfig.languageLimits ?? []).length === 0 ? (
            <Alert type="info" showIcon message="暂无语言资源限制记录。" className="mb-4" />
          ) : (
            <div className="overflow-x-auto mb-5">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-white/50 border-b border-white/10">
                    <th className="text-left py-2 pr-3">语言</th>
                    <th className="text-left py-2 pr-3">时间(ms)</th>
                    <th className="text-left py-2 pr-3">内存(KB)</th>
                    <th className="text-left py-2 pr-3">输出(KB)</th>
                    <th className="text-left py-2 pr-3">确认状态</th>
                    <th className="text-left py-2 pr-3">确认时间</th>
                  </tr>
                </thead>
                <tbody>
                  {(judgeConfig.languageLimits ?? []).map((limit) => {
                    const isHistorical = !judgeConfig.standardSolutions.some(
                      (solution) => solution.language === limit.language
                    )
                    return (
                      <tr key={limit.language} className="border-b border-white/5">
                        <td className="py-2 pr-3">
                          <Space size={4}>
                            <span>{limit.language}</span>
                            {isHistorical && <Tag color="warning">历史遗留</Tag>}
                          </Space>
                        </td>
                        <td className="py-2 pr-3">{limit.timeLimitMs}</td>
                        <td className="py-2 pr-3">{limit.memoryLimitKb}</td>
                        <td className="py-2 pr-3">{limit.outputLimitKb}</td>
                        <td className="py-2 pr-3">
                          <Tag color={limit.confirmed ? 'success' : 'default'}>
                            {limit.confirmed ? '已确认' : '待确认'}
                          </Tag>
                        </td>
                        <td className="py-2 pr-3">{formatTime(limit.confirmedAt)}</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}
          <div className="text-white/50 text-sm mb-2">Benchmark 结果</div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-white/50 border-b border-white/10">
                  <th className="text-left py-2 pr-3">语言</th>
                  <th className="text-left py-2 pr-3">主标准解</th>
                  <th className="text-left py-2 pr-3">测速状态</th>
                  <th className="text-left py-2 pr-3">p95(ms)</th>
                  <th className="text-left py-2 pr-3">max(ms)</th>
                  <th className="text-left py-2 pr-3">内存(KB)</th>
                  <th className="text-left py-2 pr-3">建议限时(ms)</th>
                </tr>
              </thead>
              <tbody>
                {judgeConfig.standardSolutions.map((solution) => (
                  <tr key={solution.language} className="border-b border-white/5">
                    <td className="py-2 pr-3">{solution.language}</td>
                    <td className="py-2 pr-3">{solution.primarySolution ? '是' : '否'}</td>
                    <td className="py-2 pr-3">{solution.benchmarkStatus || '-'}</td>
                    <td className="py-2 pr-3">{solution.p95TimeMs ?? '-'}</td>
                    <td className="py-2 pr-3">{solution.maxTimeMs ?? '-'}</td>
                    <td className="py-2 pr-3">{solution.peakMemoryKb ?? '-'}</td>
                    <td className="py-2 pr-3">{solution.suggestedTimeLimitMs ?? '-'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {!isAlgorithmReadOnly && (
            <div className="mt-5">
              <div className="text-white/50 text-sm mb-2">确认正式资源限制</div>
              <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                <Form.Item
                  name="confirmLanguage"
                  label="语言"
                  rules={[{ required: true, message: '请选择语言' }]}
                >
                  <Select
                    options={judgeConfig.standardSolutions.map((solution) => ({
                      value: solution.language,
                      label: solution.language,
                    }))}
                    onChange={(language: ProgrammingLanguage) =>
                      applyLanguageLimitForm(judgeConfig, language)
                    }
                  />
                </Form.Item>
                <Form.Item
                  name="confirmTimeLimitMs"
                  label="时间(ms)"
                  rules={[{ required: true, message: '请输入时间限制' }]}
                >
                  <InputNumber min={1} className="w-full" />
                </Form.Item>
                <Form.Item
                  name="confirmMemoryLimitKb"
                  label="内存(KB)"
                  rules={[{ required: true, message: '请输入内存限制' }]}
                >
                  <InputNumber min={1} className="w-full" />
                </Form.Item>
                <Form.Item
                  name="confirmOutputLimitKb"
                  label="输出(KB)"
                  rules={[{ required: true, message: '请输入输出限制' }]}
                >
                  <InputNumber min={1} className="w-full" />
                </Form.Item>
              </div>
              <Button type="primary" onClick={handleConfirmLanguageLimit}>
                确认限制
              </Button>
            </div>
          )}
        </>
      )}
    </>
  )

  const renderAlgorithmTabs = () => (
    <Tabs
      onChange={resetDrawerScroll}
      items={[
        {
          key: 'statement',
          label: '题面信息',
          children: renderStatementWorkspace(renderAlgorithmStatementFields()),
        },
        {
          key: 'judge-config',
          label: '判题配置',
          children: renderJudgeConfigFields(),
        },
        {
          key: 'language-limits',
          label: '资源限制',
          children: renderLanguageLimitFields(),
        },
      ]}
    />
  )

  /** 左列的编辑控件（按题型） */
  const renderEditFields = () => {
    const type = questionTypeValue
    if (!type) return null

    switch (type) {
      case 'FILE_UPLOAD':
        return renderStemField('fileContent', 16, '输入题目描述/要求，支持 Markdown')

      case 'SINGLE_CHOICE':
        return (
          <>
            {renderStemField('choiceContent', 12, '输入题目描述，支持 Markdown')}
            <Form.List name="options">
              {(fields, { add, remove }) => (
                <>
                  <div className="flex items-center justify-between mb-2">
                    <span className="text-white/50 text-sm">选项列表</span>
                    {!isAlgorithmReadOnly && (
                      <Button
                        type="dashed"
                        size="small"
                        onClick={() => add('')}
                        icon={<PlusOutlined />}
                      >
                        添加选项
                      </Button>
                    )}
                  </div>
                  {fields.map((field, index) => (
                    <Space key={field.key} align="baseline" className="mb-2">
                      <span className="text-white/40 shrink-0">
                        {String.fromCharCode(65 + index)}
                      </span>
                      <Form.Item
                        {...field}
                        rules={[{ required: true, message: '请输入选项内容' }]}
                        className="flex-1 mb-0"
                      >
                        <Input
                          placeholder={`选项 ${String.fromCharCode(65 + index)}`}
                          disabled={isAlgorithmReadOnly}
                        />
                      </Form.Item>
                      {!isAlgorithmReadOnly && fields.length > 1 && (
                        <Button
                          type="text"
                          danger
                          icon={<MinusCircleOutlined />}
                          onClick={() => remove(field.name)}
                        />
                      )}
                    </Space>
                  ))}
                </>
              )}
            </Form.List>
            <Form.Item name="correctAnswer" label="正确答案">
              <Radio.Group disabled={isAlgorithmReadOnly}>
                {(optionsValue || []).map(
                  (opt, index) =>
                    opt && (
                      <Radio key={index} value={index}>
                        {String.fromCharCode(65 + index)}. {opt}
                      </Radio>
                    )
                )}
              </Radio.Group>
            </Form.Item>
          </>
        )

      case 'MULTIPLE_CHOICE':
        return (
          <>
            {renderStemField('choiceContent', 12, '输入题目描述，支持 Markdown')}
            <Form.List name="options">
              {(fields, { add, remove }) => (
                <>
                  <div className="flex items-center justify-between mb-2">
                    <span className="text-white/50 text-sm">选项列表</span>
                    {!isAlgorithmReadOnly && (
                      <Button
                        type="dashed"
                        size="small"
                        onClick={() => add('')}
                        icon={<PlusOutlined />}
                      >
                        添加选项
                      </Button>
                    )}
                  </div>
                  {fields.map((field, index) => (
                    <Space key={field.key} align="baseline" className="mb-2">
                      <span className="text-white/40 shrink-0">
                        {String.fromCharCode(65 + index)}
                      </span>
                      <Form.Item
                        {...field}
                        rules={[{ required: true, message: '请输入选项内容' }]}
                        className="flex-1 mb-0"
                      >
                        <Input
                          placeholder={`选项 ${String.fromCharCode(65 + index)}`}
                          disabled={isAlgorithmReadOnly}
                        />
                      </Form.Item>
                      {!isAlgorithmReadOnly && fields.length > 1 && (
                        <Button
                          type="text"
                          danger
                          icon={<MinusCircleOutlined />}
                          onClick={() => remove(field.name)}
                        />
                      )}
                    </Space>
                  ))}
                </>
              )}
            </Form.List>
            <Form.Item name="correctAnswers" label="正确答案">
              <Checkbox.Group disabled={isAlgorithmReadOnly}>
                {(optionsValue || []).map(
                  (opt, index) =>
                    opt && (
                      <Checkbox key={index} value={index}>
                        {String.fromCharCode(65 + index)}. {opt}
                      </Checkbox>
                    )
                )}
              </Checkbox.Group>
            </Form.Item>
          </>
        )

      case 'ALGORITHM':
        // 算法题的题面字段由「题面信息」tab 内部的左右分栏承载
        return renderAlgorithmStatementFields()

      default:
        return null
    }
  }

  /** 从当前表单值构造预览数据（白名单，不含答案/运行用例/语言模板） */
  const buildPreview = (values: Record<string, unknown>) =>
    buildPreviewStatement(values as unknown as PreviewSourceValues)

  /** 考生端题面的只读渲染（查看态，或移动端的“预览”页签） */
  const renderPreviewOnly = () => (
    <Form.Item noStyle shouldUpdate>
      {(instance) => (
        <div className="overflow-x-auto">
          <DeferredStatementPreview statement={buildPreview(instance.getFieldsValue(true))} />
        </div>
      )}
    </Form.Item>
  )

  /**
   * 题面工作区：左列全部编辑控件，右列考生端版式预览。
   *
   * 宽视口左右分栏、窄视口退化为「编辑 / 预览」二选一。
   * 三层高度/滚动职责在这里分清：
   *   - 抽屉 body：唯一的纵向滚动容器，元信息与整个左列都随它滚
   *   - 左列：不设溢出，随内容自然变长（编辑器都是 autoSize）
   *   - 右列：sticky + 视口高度上限，自身保留滚动，编辑时始终看得见
   * 全程不需要 flex 高度链，也不需要 min-h 魔法下限。
   */
  const renderStatementWorkspace = (editFields: ReactNode) => {
    if (isAlgorithmReadOnly) return renderPreviewOnly()

    const splitView = Boolean(screens.lg)
    const preview = (
      <Form.Item noStyle shouldUpdate>
        {(instance) => (
          <DeferredStatementPreview statement={buildPreview(instance.getFieldsValue(true))} />
        )}
      </Form.Item>
    )

    if (!splitView) {
      return (
        <div className="flex flex-col gap-4">
          <Segmented
            value={mobilePane}
            onChange={(value) => setMobilePane(value as 'edit' | 'preview')}
            options={[
              { label: '编辑题面', value: 'edit' },
              { label: '预览题面', value: 'preview' },
            ]}
          />
          {mobilePane === 'edit' ? editFields : preview}
        </div>
      )
    }

    return (
      <div className="flex gap-6">
        <div className="w-1/2 min-w-0 pr-1" data-testid="statement-edit-pane">
          {editFields}
        </div>
        <div
          className="question-drawer-preview-pane w-1/2 min-w-0 border-l border-white/[0.08] pl-6"
          data-testid="statement-preview-pane"
        >
          <p className="text-xs text-white/35 mb-3">考生端题面预览</p>
          {preview}
        </div>
      </div>
    )
  }

  const renderContentFields = () => {
    if (!questionTypeValue) return null
    if (questionTypeValue === 'ALGORITHM' && !isViewMode) return renderAlgorithmTabs()
    return renderStatementWorkspace(renderEditFields())
  }

  const isAlgorithm = questionTypeValue === 'ALGORITHM'

  return (
    <Drawer
      title={drawerTitle}
      open={open}
      onClose={onClose}
      width={drawerWidth}
      styles={{
        // 抽屉 body 是唯一滚动容器；左右两列不再各自开滚动条
        body: { overflowY: 'auto', overflowX: 'hidden' },
      }}
      footer={
        isViewMode ? (
          <div className="flex justify-end gap-2">
            {question && (
              <Button danger onClick={() => onDelete(question)}>
                删除
              </Button>
            )}
            <Button type="primary" onClick={onEdit}>
              编辑
            </Button>
          </div>
        ) : (
          <div className="flex justify-end gap-2">
            <Button onClick={onClose}>取消</Button>
            {isAlgorithm && (
              <Button onClick={() => handleSubmit(true)}>
                {isCreateMode ? '创建并生成测试数据' : '保存并生成测试数据'}
              </Button>
            )}
            <Button type="primary" onClick={() => handleSubmit(false)}>
              {isCreateMode ? '创建' : '保存'}
            </Button>
          </div>
        )
      }
    >
      <Form
        ref={attachFormRef}
        form={form}
        layout="vertical"
        disabled={isViewMode}
        initialValues={{
          questionType: 'FILE_UPLOAD',
          options: [''],
          examples: [],
          runTestCases: [],
          starterCodeTemplates: [],
          correctAnswer: -1,
          correctAnswers: [],
          generatorLanguage: 'python',
          generatorSource: '',
          primaryStandardLanguage: 'python',
          benchmarkRepeatTimes: 5,
          marginMultiplier: 1.2,
          minExtraMs: 50,
          roundToMs: 50,
          standardSolutions: [],
          testcases: [],
          confirmTimeLimitMs: null,
          confirmMemoryLimitKb: null,
          confirmOutputLimitKb: 1024,
        }}
      >
        {/* 题型元信息：不随左右分栏收缩 */}
        <div className="shrink-0">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <Form.Item
              name="questionNo"
              label="题号"
              rules={[{ required: true, message: '请输入题号' }]}
            >
              <InputNumber min={1} placeholder="题号" className="w-full" />
            </Form.Item>

            <Form.Item
              name="questionType"
              label="题型"
              rules={[{ required: true, message: '请选择题型' }]}
            >
              <Select options={QUESTION_TYPE_OPTIONS} placeholder="选择题型" />
            </Form.Item>
          </div>

          <Form.Item name="title" label="标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input placeholder="题目标题" />
          </Form.Item>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <Form.Item
              name="score"
              label="分值"
              rules={[{ required: true, message: '请输入分值' }]}
            >
              <InputNumber min={0} precision={1} placeholder="分值" className="w-full" />
            </Form.Item>

            <Form.Item label="附件">
              <Space size={8}>
                <Upload
                  beforeUpload={handleUpload}
                  showUploadList={false}
                  accept=".pdf,.doc,.docx,.zip,.rar,.png,.jpg,.jpeg"
                >
                  <Button icon={<PaperClipOutlined />} disabled={isViewMode}>
                    {attachmentIdValue ? '更换附件' : '上传附件'}
                  </Button>
                </Upload>
                {attachmentIdValue ? (
                  <span className="text-white/50 text-sm">已上传 (ID: {attachmentIdValue})</span>
                ) : null}
              </Space>
            </Form.Item>
          </div>

          {/* 附件 ID 单独用隐藏字段承载：Upload 不能被带 name 的 Form.Item 包裹，
              否则其 onChange 会把 { file, fileList } 对象写进字段，提交时后端无法反序列化为 Long */}
          <Form.Item name="attachmentId" hidden>
            <Input />
          </Form.Item>
        </div>

        {isCreateMode && isAlgorithm && !problemMode && (
          <AlgorithmSourceFields
            onSelect={(problem) => {
              form.setFieldsValue({
                title: problem.title,
                ...parseContentToForm(problem.content, 'ALGORITHM'),
              })
            }}
          />
        )}
        {renderContentFields()}
      </Form>
      <Modal
        title="AI 推荐的数据范围"
        open={constraintsModalOpen}
        onOk={handleConfirmConstraintsRecommendation}
        onCancel={handleCancelConstraintsRecommendation}
        okText={aiDraftStage === 'generate' ? '正在生成配置' : '确认并生成配置'}
        cancelText="取消"
        confirmLoading={aiDraftStage === 'generate'}
        closable={aiDraftStage !== 'generate'}
        mask={{ closable: false }}
        keyboard={aiDraftStage !== 'generate'}
        cancelButtonProps={{ disabled: aiDraftStage === 'generate' }}
        okButtonProps={{ disabled: !recommendedConstraints.trim() }}
        destroyOnHidden={false}
      >
        <Alert
          type="info"
          showIcon
          className="mb-4"
          title="请检查数据规模、取值上下界和特殊约束。后续所有用例将按确认后的范围生成。"
        />
        <Input.TextArea
          aria-label="推荐数据范围"
          value={recommendedConstraints}
          onChange={(event) => setRecommendedConstraints(event.target.value)}
          disabled={aiDraftStage === 'generate'}
          autoSize={{ minRows: 6, maxRows: 16 }}
          placeholder="数据范围不能为空"
        />
      </Modal>
    </Drawer>
  )
}
