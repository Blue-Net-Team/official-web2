import type { CreateQuestionRequestDTO, JudgeProblemConfigDTO } from './assessment.dto'
import type { AlgorithmProblemDTO } from './algorithm-problem.dto'

const reference: CreateQuestionRequestDTO = {
  assessmentTimeId: 1,
  questionNo: 1,
  questionType: 'ALGORITHM',
  title: 'A+B',
  score: 10,
  algorithmSourceMode: 'REFERENCE',
  algorithmProblemId: 99,
}

const fork: CreateQuestionRequestDTO = {
  ...reference,
  algorithmSourceMode: 'FORK',
  algorithmProblemId: undefined,
  sourceProblemId: 99,
  problemScope: 'PRIVATE',
}

const privateProblem: AlgorithmProblemDTO = {
  id: 1,
  title: 'Private draft',
  content: { type: 'algorithm', content: 'draft', starterCode: { python: 'print(1)' } },
  scope: 'PRIVATE',
  sourceProblemId: null,
  judgeStatus: 'DRAFT',
  referenceCount: 0,
  createdBy: 7,
  createdAt: null,
  updatedAt: null,
}

const readyConfig: JudgeProblemConfigDTO = {
  id: 1,
  problemId: 1,
  generatorLanguage: 'python',
  generatorObjectKey: 'problems/1/current/generator/main.py',
  generatorSource: 'print(1)',
  manifestObjectKey: 'problems/1/current/manifest/main.json',
  primaryStandardLanguage: 'python',
  status: 'READY',
  benchmarkRepeatTimes: 5,
  marginMultiplier: 1.2,
  minExtraMs: 50,
  roundToMs: 50,
  standardSolutions: [],
  testcases: [],
  languageLimits: [],
}

void reference
void fork
void privateProblem
void readyConfig
