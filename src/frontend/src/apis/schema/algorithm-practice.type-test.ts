import type {
  PracticeJobPollingResponse,
  PracticeSubmissionSummary,
} from './algorithm-practice.dto'

const submission: PracticeSubmissionSummary = {
  id: 1,
  problemId: 2,
  language: 'python',
  status: 'SUCCEEDED',
  resultCode: 'AC',
  acceptedCount: 2,
  testcaseCount: 2,
}

const polling: PracticeJobPollingResponse = {
  judgeJobId: 3,
  testcaseType: 'FORMAL',
  status: 'SUCCEEDED',
  caseResults: [],
  submission,
}

// @ts-expect-error 练习响应不包含考核 judgement
void polling.judgement
void submission
