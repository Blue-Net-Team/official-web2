'use client'

import GenericJudgeResultPanel from '@/components/Judge/JudgeResultPanel'
import type { JudgeResultPanelProps } from './types'

export default function JudgeResultPanel({
  judgeResult,
  visibleCaseResults,
}: JudgeResultPanelProps) {
  return (
    <GenericJudgeResultPanel
      judgeResult={judgeResult}
      visibleCaseResults={visibleCaseResults}
      resultCode={judgeResult?.judgement?.resultCode}
    />
  )
}
