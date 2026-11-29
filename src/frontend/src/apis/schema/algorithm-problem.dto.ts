import type { AlgorithmContent, JudgeProblemConfigStatus } from './assessment.dto'

export type AlgorithmProblemScope = 'PRIVATE' | 'BANK'
export type AlgorithmSourceMode = 'REFERENCE' | 'NEW' | 'FORK'

export interface AlgorithmProblemDTO {
  id: number
  title: string
  content: AlgorithmContent
  scope: AlgorithmProblemScope
  sourceProblemId: number | null
  judgeStatus: JudgeProblemConfigStatus
  referenceCount: number
  createdBy: number | null
  createdAt: string | null
  updatedAt: string | null
}

export interface AlgorithmProblemUsageDTO {
  questionId: number
  assessmentTimeId: number
  questionNo: number
  score: number
}

export interface CreateAlgorithmProblemRequestDTO {
  title: string
  content: AlgorithmContent
  scope?: AlgorithmProblemScope
}

export interface UpdateAlgorithmProblemRequestDTO {
  title: string
  content: AlgorithmContent
}
