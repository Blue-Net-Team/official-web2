import type {
  AlgorithmContent,
  AlgorithmTestcaseType,
  JudgeCaseResultDTO,
  JudgeCaseStatus,
  JudgeJobStatus,
  ProgrammingLanguage,
} from './assessment.dto'

export type PracticeProgressStatus = 'NOT_SUBMITTED' | 'ATTEMPTED' | 'ACCEPTED'

export interface PracticeProblemListItem {
  id: number
  title: string
  languages: string[]
  progress: PracticeProgressStatus
  firstAcceptedAt?: string | null
  latestSubmissionId?: number | null
  latestResultCode?: JudgeCaseStatus | null
  updatedAt?: string | null
}

export interface PracticeLanguageLimit {
  language: string
  timeLimitMs: number
  memoryLimitKb: number
  outputLimitKb: number
}

export interface PracticeProblemDetail {
  id: number
  title: string
  content: AlgorithmContent
  languageLimits: PracticeLanguageLimit[]
}

export interface PracticeRunRequest {
  language: ProgrammingLanguage
  sourceCode: string
  testcaseType?: Exclude<AlgorithmTestcaseType, 'FORMAL'>
  customInput?: string | null
}

export interface PracticeSubmitRequest {
  language: ProgrammingLanguage
  sourceCode: string
}

export interface PracticeSubmitResponse {
  submissionId?: number | null
  judgeJobId: number
  testcaseType: AlgorithmTestcaseType
  status: JudgeJobStatus
}

export interface PracticeSubmissionSummary {
  id: number
  problemId: number
  language: ProgrammingLanguage
  status: JudgeJobStatus
  resultCode?: JudgeCaseStatus | null
  acceptedCount: number
  testcaseCount: number
  maxTimeUsedMs?: number | null
  maxMemoryUsedKb?: number | null
  statusMessage?: string | null
  judgedAt?: string | null
  createdAt?: string | null
}

export interface PracticeSubmissionDetail {
  submission: PracticeSubmissionSummary
  sourceCode: string
  caseResults: JudgeCaseResultDTO[]
}

export interface PracticeJobPollingResponse {
  judgeJobId: number
  testcaseType: AlgorithmTestcaseType
  status: JudgeJobStatus
  statusMessage?: string | null
  caseResults: JudgeCaseResultDTO[]
  /** 练习结果摘要；刻意不使用考核 judgement。 */
  submission?: PracticeSubmissionSummary | null
}
